package com.nextroundprep.results.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The candidate's own note on a session they sat. */
public record CandidateFeedbackRequest(
        @NotBlank @Size(max = 10_000) String content, @Min(1) @Max(5) Integer rating) {}
