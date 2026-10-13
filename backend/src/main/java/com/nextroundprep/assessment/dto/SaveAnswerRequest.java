package com.nextroundprep.assessment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * One autosave.
 *
 * <p>Every field is optional: clearing an answer is a legitimate action, and
 * the client sends whichever shape the question type calls for. The server
 * decides which fields are meaningful, so a client cannot smuggle in an
 * option selection on a free-text question.
 */
public record SaveAnswerRequest(
        @Size(max = 60_000, message = "Answer is too long") String answerText,
        Boolean booleanAnswer,
        @Size(max = 20, message = "Too many options selected") List<UUID> selectedOptionIds,
        @Min(value = 0, message = "Time spent cannot be negative")
                @Max(value = 86_400, message = "Time spent looks implausible")
                Integer timeSpentSeconds,
        Boolean flagged) {}
