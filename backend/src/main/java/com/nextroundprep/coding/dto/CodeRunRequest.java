package com.nextroundprep.coding.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * A press of Run or Submit.
 *
 * <p>{@code assessmentQuestionId} links the attempt to a served question when
 * the IDE is open inside an interview. It is validated for ownership server
 * side; a candidate cannot attach their submission to someone else's session.
 */
public record CodeRunRequest(
        @NotBlank @Size(max = 30) String language,
        @NotNull @Size(max = 200_000, message = "source code is too long") String sourceCode,
        @Size(max = 10_000) String stdin,
        UUID assessmentQuestionId) {}
