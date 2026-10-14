package com.nextroundprep.security.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.nextroundprep.config.RateLimitProperties;

import com.nextroundprep.security.ratelimit.RateLimiter.Bucket;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Unit tests for the fixed-window counter behind the rate limit filter. */
@DisplayName("Rate limiter")
class RateLimiterTest {

    /** 12:00:10 UTC — ten seconds into a window, so 50 seconds remain. */
    private static final Instant NOW = Instant.parse("2026-01-01T12:00:10Z");

    private final RateLimitProperties properties = new RateLimitProperties();

    private RateLimiter limiterAt(Instant instant) {
        return new RateLimiter(properties, Clock.fixed(instant, ZoneOffset.UTC));
    }

    private boolean allowsCalls(RateLimiter limiter, Bucket bucket, String caller, int times) {
        boolean allowed = true;
        for (int i = 0; i < times; i++) {
            allowed = limiter.check(bucket, caller).allowed() && allowed;
        }
        return allowed;
    }

    @Nested
    @DisplayName("within one window")
    class WithinOneWindow {

        @Test
        @DisplayName("allows exactly the configured number of requests")
        void allowsUpToTheLimit() {
            properties.setAuthRequestsPerMinute(3);
            RateLimiter limiter = limiterAt(NOW);

            assertThat(allowsCalls(limiter, Bucket.AUTH, "ip:198.51.100.7", 3)).isTrue();
        }

        @Test
        @DisplayName("refuses the next request and says when to retry")
        void refusesBeyondTheLimit() {
            properties.setAuthRequestsPerMinute(3);
            RateLimiter limiter = limiterAt(NOW);
            allowsCalls(limiter, Bucket.AUTH, "ip:198.51.100.7", 3);

            RateLimiter.Decision decision = limiter.check(Bucket.AUTH, "ip:198.51.100.7");

            assertThat(decision.allowed()).isFalse();
            // Ten seconds into the minute, so fifty remain.
            assertThat(decision.retryAfterSeconds()).isEqualTo(50);
        }

        @Test
        @DisplayName("counts each caller separately")
        void callersDoNotShareAnAllowance() {
            properties.setAuthRequestsPerMinute(2);
            RateLimiter limiter = limiterAt(NOW);
            allowsCalls(limiter, Bucket.AUTH, "user:alice", 2);

            assertThat(limiter.check(Bucket.AUTH, "user:alice").allowed()).isFalse();
            assertThat(limiter.check(Bucket.AUTH, "user:bob").allowed()).isTrue();
        }

        @Test
        @DisplayName("counts each bucket separately, so an exhausted login quota still permits API calls")
        void bucketsDoNotShareAnAllowance() {
            properties.setAuthRequestsPerMinute(1);
            properties.setApiRequestsPerMinute(10);
            RateLimiter limiter = limiterAt(NOW);

            assertThat(limiter.check(Bucket.AUTH, "user:alice").allowed()).isTrue();
            assertThat(limiter.check(Bucket.AUTH, "user:alice").allowed()).isFalse();
            assertThat(limiter.check(Bucket.API, "user:alice").allowed()).isTrue();
        }

        @Test
        @DisplayName("throttles code execution hardest, because it is the expensive path")
        void codeRunHasItsOwnLimit() {
            properties.setCodeRunPerMinute(2);
            RateLimiter limiter = limiterAt(NOW);

            assertThat(allowsCalls(limiter, Bucket.CODE_RUN, "user:alice", 2)).isTrue();
            assertThat(limiter.check(Bucket.CODE_RUN, "user:alice").allowed()).isFalse();
        }
    }

    @Test
    @DisplayName("starts a fresh allowance in the next window")
    void windowResets() {
        properties.setAuthRequestsPerMinute(1);
        RateLimiter limiter = limiterAt(NOW);
        assertThat(limiter.check(Bucket.AUTH, "user:alice").allowed()).isTrue();
        assertThat(limiter.check(Bucket.AUTH, "user:alice").allowed()).isFalse();

        RateLimiter later = new RateLimiter(properties, Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC));
        // Same properties, a later clock: the key is rebuilt for the new minute.
        assertThat(later.check(Bucket.AUTH, "user:alice").allowed()).isTrue();
    }

    @Test
    @DisplayName("lets everything through when disabled")
    void disabledAllowsEverything() {
        properties.setEnabled(false);
        properties.setAuthRequestsPerMinute(1);
        RateLimiter limiter = limiterAt(NOW);

        assertThat(allowsCalls(limiter, Bucket.AUTH, "user:alice", 50)).isTrue();
    }

    @Test
    @DisplayName("treats a non-positive limit as no limit rather than as a lockout")
    void zeroLimitMeansUnlimited() {
        properties.setApiRequestsPerMinute(0);
        RateLimiter limiter = limiterAt(NOW);

        assertThat(allowsCalls(limiter, Bucket.API, "user:alice", 20)).isTrue();
    }
}
