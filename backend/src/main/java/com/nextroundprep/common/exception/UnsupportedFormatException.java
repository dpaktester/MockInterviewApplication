package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/** The supplied upload or import format is not supported. */
public class UnsupportedFormatException extends ApiException {

    public UnsupportedFormatException(String message) {
        super(ErrorCode.UNSUPPORTED_MEDIA_TYPE, message);
    }
}
