package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/** The request conflicts with the current state of the resource. */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }

    protected ConflictException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }
}
