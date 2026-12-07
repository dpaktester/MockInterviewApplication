package com.nextroundprep.results.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * A reviewer's mark for one rubric against one behavioral answer.
 *
 * <p>{@code evidence} is mandatory and length-checked: a rubric score with no
 * quoted justification is an opinion, not an assessment.
 */
public record RubricScoreRequest(
        @NotNull UUID rubricId,
        @NotNull @DecimalMin("0.00") BigDecimal score,
        @NotNull @Size(min = 10, max = 4000) String evidence,
        @Size(max = 4000) String rationale) {}
