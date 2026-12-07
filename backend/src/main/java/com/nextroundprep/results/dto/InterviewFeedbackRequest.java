package com.nextroundprep.results.dto;

import com.nextroundprep.results.entity.Recommendation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A recruiter's write-up of an interview. Never shown to the candidate. */
public record InterviewFeedbackRequest(
        @NotNull Recommendation overallRecommendation,
        @Size(max = 10_000) String strengths,
        @Size(max = 10_000) String concerns,
        @Size(max = 10_000) String notes,
        @Size(max = 20_000) String competencyRatingsJson) {}
