package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/**
 * The requested resource does not exist, or the caller is not allowed to know
 * that it exists.
 *
 * <p>Ownership checks throw this rather than {@link ForbiddenException} on
 * purpose: answering {@code 403} for someone else's assessment would confirm
 * that the id is real, which is an enumeration oracle. {@link
 * ForbiddenException} is reserved for actions the caller's <em>role</em> may
 * never perform, where no such inference is possible.
 */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(ErrorCode.NOT_FOUND, message);
    }

    /**
     * Builds a message that names the resource type but not the id, so ids are
     * not echoed into logs or client-side error toasts.
     */
    public static NotFoundException of(String resourceType) {
        return new NotFoundException(resourceType + " not found");
    }
}
