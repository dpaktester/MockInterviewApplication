package com.nextroundprep.question.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * An administrator's decision on a submitted question.
 *
 * <p>A rejection requires a reason: "rejected, no explanation" is useless to
 * the author and the workflow would stall.
 */
@Schema(description = "Approve or reject a question awaiting review")
public record ReviewDecisionRequest(@Size(max = 1000) String comments) {}
