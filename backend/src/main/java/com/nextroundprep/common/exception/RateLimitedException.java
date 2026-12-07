package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/** The caller exceeded a rate limit; {@link #getRetryAfterSeconds()} feeds the {@code Retry-After} header. */
public class RateLimitedException extends ApiException {

    private final transient long retryAfterSeconds;

    public RateLimitedException(String message, long retryAfterSeconds) {
        super(ErrorCode.RATE_LIMITED, message);
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
