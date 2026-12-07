package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/** An upload or submission exceeded the configured size limit. */
public class PayloadTooLargeException extends ApiException {

    public PayloadTooLargeException(String message) {
        super(ErrorCode.PAYLOAD_TOO_LARGE, message);
    }
}
