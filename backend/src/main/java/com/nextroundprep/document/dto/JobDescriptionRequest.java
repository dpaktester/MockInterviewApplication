package com.nextroundprep.document.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** A job description pasted as text rather than uploaded as a file. */
public record JobDescriptionRequest(
        @NotBlank(message = "A title is required") @Size(max = 250) String title,
        @Size(max = 200) String company,
        @NotBlank(message = "Paste the job description text")
                @Size(max = 100_000, message = "The job description is too long")
                String rawText,
        UUID jobRoleId,
        Integer minExperienceMonths,
        Integer maxExperienceMonths,
        Boolean shared) {}
