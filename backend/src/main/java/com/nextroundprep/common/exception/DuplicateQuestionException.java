package com.nextroundprep.common.exception;

import com.nextroundprep.common.error.ErrorCode;

/**
 * An equivalent question already exists in the same skill area.
 *
 * <p>Distinct from a plain {@link ConflictException} because bulk import needs
 * to tell "this row duplicates an existing question" apart from every other
 * conflict in order to report a {@code duplicateCount} and continue.
 */
public class DuplicateQuestionException extends ConflictException {

    private final transient String contentHash;

    public DuplicateQuestionException(String message, String contentHash) {
        super(ErrorCode.DUPLICATE_QUESTION, message);
        this.contentHash = contentHash;
    }

    public String getContentHash() {
        return contentHash;
    }
}
