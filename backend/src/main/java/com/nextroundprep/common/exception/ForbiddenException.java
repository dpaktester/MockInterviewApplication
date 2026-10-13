package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/**
 * The caller's role may never perform this action.
 *
 * <p>Use this only when the refusal leaks nothing: "recruiters cannot author
 * questions" is safe to state plainly. For "this row exists but is not yours",
 * throw {@link NotFoundException} instead.
 */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(ErrorCode.FORBIDDEN, message);
    }
}
