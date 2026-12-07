package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/**
 * A referenced identifier did not resolve to a row — for example an import
 * naming a skill code that is not in the catalog.
 *
 * <p>Mapped to {@code 422}, not {@code 404}: the request itself was addressed
 * correctly, but its content referred to something that does not exist.
 */
public class UnknownReferenceException extends ApiException {

    public UnknownReferenceException(String message) {
        super(ErrorCode.UNKNOWN_REFERENCE, message);
    }
}
