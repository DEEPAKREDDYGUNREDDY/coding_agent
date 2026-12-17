package com.example.coding_agent.Service;

import com.anthropic.core.http.Headers;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.example.coding_agent.Model.ModelCallException;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/** Turns any failure into a ModelCallException: retryable or fatal. */
public final class ErrorClassifier {

    private static final Set<Integer> RETRYABLE = Set.of(408, 409, 500, 502, 503, 504, 529);

    private ErrorClassifier() {}

    public static ModelCallException classify(Throwable t) {
        if (t instanceof ModelCallException already) return already;

        AnthropicServiceException api = find(t, AnthropicServiceException.class);
        if (api != null) {
            int status = api.statusCode();
            Headers h = api.headers();
            String requestId   = first(h, "request-id");
            String shouldRetry = first(h, "x-should-retry");
            Duration retryAfter = parseSeconds(first(h, "retry-after"));
            boolean retryable = decide(status, shouldRetry, retryAfter);
            return new ModelCallException("HTTP " + status + ": " + api.getMessage(),
                    status, retryable, retryAfter, requestId, t);
        }

        if (find(t, AnthropicIoException.class) != null || find(t, IOException.class) != null) {
            return new ModelCallException("Network error: " + t.getMessage(), -1, true, null, null, t);
        }

        return new ModelCallException("Unexpected error: " + t.getMessage(), -1, false, null, null, t);
    }

    static boolean decide(int status, String shouldRetry, Duration retryAfter) {
        if ("false".equalsIgnoreCase(shouldRetry)) return false;  // server says don't
        if (status == 429) return retryAfter != null;             // no retry-after = spend cap, retrying won't help
        if ("true".equalsIgnoreCase(shouldRetry)) return true;    // server says do
        return RETRYABLE.contains(status);                         // 400/401/403/404/413 -> fatal
    }

    private static String first(Headers headers, String name) {
        if (headers == null) return null;
        List<String> values = headers.values(name);
        return values.isEmpty() ? null : values.get(0);
    }

    private static Duration parseSeconds(String value) {
        if (value == null) return null;
        try {
            return Duration.ofMillis((long) (Double.parseDouble(value.trim()) * 1000));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static <T extends Throwable> T find(Throwable t, Class<T> type) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (type.isInstance(c)) return type.cast(c);
        }
        return null;
    }
}