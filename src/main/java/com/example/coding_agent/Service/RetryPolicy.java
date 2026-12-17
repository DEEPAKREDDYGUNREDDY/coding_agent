package com.example.coding_agent.Service;

import com.example.coding_agent.Model.ModelCallException;
import com.example.coding_agent.config.CodePilotProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

@Component
public class RetryPolicy {

    private static final Logger log = LoggerFactory.getLogger(RetryPolicy.class);

    /** Lets tests skip real sleeping. */
    public interface Sleeper {
        void sleep(Duration d) throws InterruptedException;
    }

    public record Result<T>(T value, int attempts) {}

    private final CodePilotProperties.Retry cfg;
    private final Sleeper sleeper;

    @Autowired
    public RetryPolicy(CodePilotProperties props) {
        this(props.retry(), d -> Thread.sleep(d.toMillis()));
    }

    public RetryPolicy(CodePilotProperties.Retry cfg, Sleeper sleeper) {
        this.cfg = cfg;
        this.sleeper = sleeper;
    }

    public <T> Result<T> execute(Supplier<T> call) {
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return new Result<>(call.get(), attempt);
            } catch (RuntimeException e) {
                ModelCallException err = ErrorClassifier.classify(e);
                if (!err.isRetryable() || attempt >= cfg.maxAttempts()) {
                    throw err;   // fatal, or out of attempts
                }
                Duration wait = delayFor(attempt, err.retryAfter());
                log.warn("attempt {} failed (status={}, request-id={}), retrying in {} ms",
                        attempt, err.status(), err.requestId(), wait.toMillis());
                try {
                    sleeper.sleep(wait);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw err;
                }
            }
        }
    }

    /** retry-after wins; otherwise exponential backoff, capped, with jitter. */
    Duration delayFor(int attempt, Duration retryAfter) {
        if (retryAfter != null) return retryAfter;
        double base = cfg.initialBackoff().toMillis() * Math.pow(cfg.multiplier(), attempt - 1);
        long capped = (long) Math.min(base, cfg.maxBackoff().toMillis());
        long jittered = capped / 2 + ThreadLocalRandom.current().nextLong(capped / 2 + 1);  // 50-100%
        return Duration.ofMillis(jittered);
    }
}