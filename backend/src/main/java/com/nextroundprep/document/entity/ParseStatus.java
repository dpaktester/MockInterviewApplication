package com.nextroundprep.document.entity;

/**
 * How far a document has got through text extraction.
 *
 * <p>Parsing is allowed to fail. Résumé and job-description upload are
 * optional by specification (§7), and the interview falls back to the
 * candidate's declared role, skills and experience, so a {@code FAILED}
 * document is a degraded input rather than a broken session.
 */
public enum ParseStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED,
    UNSUPPORTED
}
