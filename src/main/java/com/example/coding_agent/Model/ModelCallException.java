package com.example.coding_agent.Model;

import java.time.Duration;

/** Our own error type. The rest of CodePilot never sees SDK exceptions. */
public class ModelCallException extends RuntimeException {

    private final int status;            // HTTP status, -1 for network errors
    private final boolean retryable;
    private final Duration retryAfter;   // null if the server didn't say
    private final String requestId;      // give this to Anthropic support

    public ModelCallException(String message, int status, boolean retryable,
                              Duration retryAfter, String requestId, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.retryable = retryable;
        this.retryAfter = retryAfter;
        this.requestId = requestId;
    }

    public int status()           { return status; }
    public boolean isRetryable()  { return retryable; }
    public Duration retryAfter()  { return retryAfter; }
    public String requestId()     { return requestId; }
}