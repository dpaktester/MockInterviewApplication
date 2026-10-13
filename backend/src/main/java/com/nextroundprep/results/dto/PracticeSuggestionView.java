package com.nextroundprep.results.dto;

import java.util.UUID;

/**
 * A question suggested for further practice.
 *
 * <p>Carries the prompt and the reason only. There is no field for the
 * expected answer, options or explanation, so a suggestion cannot leak an
 * answer key the candidate has not yet earned.
 */
public record PracticeSuggestionView(
        UUID questionId,
        String publicRef,
        String questionText,
        String skill,
        String topic,
        String difficulty,
        String reason) {}
