package com.nextroundprep.security.ratelimit;

import com.nextroundprep.config.RateLimitProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Fixed-window request counter, one window per caller and bucket (spec 16).
 *
 * <p>In memory on purpose. A single instance is the deployment this project
 * documents, and an in-process counter cannot be wrong about its own traffic.
 * It is also not shared: with several replicas each enforces its own share of
 * the limit, which is why the configured numbers are a brute-force and cost
 * control rather than an exact quota.
 *
 * <p>A fixed window admits up to twice the limit across a window boundary.
 * That is accepted: the goal is to stop scripted abuse, not to meter billing.
 */
@Component
public class RateLimiter {

    /** How long an idle counter is kept before the sweep discards it. */
    private static final Duration RETENTION = Duration.ofMinutes(10);

    /** Above this many live counters, every call also sweeps. */
    private static final int SWEEP_THRESHOLD = 1024;

    private final RateLimitProperties properties;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimiter(RateLimitProperties properties) {
        this(properties, Clock.systemUTC());
    }

    /** Test seam: lets a test move time without sleeping. */
    RateLimiter(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /** What is being limited; each bucket counts independently. */
    public enum Bucket {
        AUTH,
        API,
        CODE_RUN
    }

    /**
     * Records one request.
     *
     * @return the decision, which carries the seconds to wait when refused
     */
    public Decision check(Bucket bucket, String callerKey) {
        if (!properties.isEnabled()) {
            return Decision.ok();
        }

        int limit = limitFor(bucket);
        if (limit <= 0) {
            return Decision.ok();
        }

        Instant now = clock.instant();
        long minute = now.getEpochSecond() / 60;
        String key = bucket.name() + '|' + callerKey;

        Window window =
                windows.compute(
                        key,
                        (ignored, existing) ->
                                existing == null || existing.minute != minute
                                        ? new Window(minute)
                                        : existing);

        int used = window.count.incrementAndGet();
        sweepOccasionally(minute);

        if (used > limit) {
            long retryAfter = 60 - (now.getEpochSecond() % 60);
            return Decision.tooMany(Math.max(1, retryAfter));
        }
        return Decision.ok();
    }

    private int limitFor(Bucket bucket) {
        return switch (bucket) {
            case AUTH -> properties.getAuthRequestsPerMinute();
            case API -> properties.getApiRequestsPerMinute();
            case CODE_RUN -> properties.getCodeRunPerMinute();
        };
    }

    /**
     * Drops counters nobody has touched recently.
     *
     * <p>Without this the map is an unbounded cache keyed partly by client IP,
     * which is a slow memory leak an attacker can accelerate.
     */
    private void sweepOccasionally(long minute) {
        if (windows.size() < SWEEP_THRESHOLD) {
            return;
        }
        long cutoff = minute - RETENTION.toMinutes();
        windows.values().removeIf(window -> window.minute < cutoff);
    }

    /** Forgets every counter. Used by tests and after a configuration change. */
    public void reset() {
        windows.clear();
    }

    private static final class Window {
        private final long minute;
        private final AtomicInteger count = new AtomicInteger();

        private Window(long minute) {
            this.minute = minute;
        }
    }

    /** The outcome of a single {@link #check} call. */
    public record Decision(boolean allowed, long retryAfterSeconds) {

        static Decision ok() {
            return new Decision(true, 0);
        }

        static Decision tooMany(long retryAfterSeconds) {
            return new Decision(false, retryAfterSeconds);
        }
    }
}

