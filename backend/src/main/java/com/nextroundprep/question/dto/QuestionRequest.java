package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.QuestionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Create or replace a bank question.
 *
 * <p>The review status is deliberately absent: it is a consequence of who is
 * writing and of the approval endpoints, never something a client can assert
 * for itself.
 */
@Schema(description = "Authoring payload for a bank question")
public record QuestionRequest(
        @NotBlank @Size(min = 10, max = 20000) String questionText,
        @NotNull QuestionType questionType,
        @NotNull UUID primarySkillId,
        UUID jobFamilyId,
        @Size(max = 150) String topic,
        @Size(max = 150) String subtopic,
        @Min(0) int minExperienceMonths,
        @Min(0) Integer maxExperienceMonths,
        @Size(max = 60) String seniorityBand,
        @NotNull Difficulty difficulty,
        @Size(max = 20000) String expectedAnswer,
        @Size(max = 20000) String rubricJson,
        @Size(max = 20000) String explanation,
        @DecimalMin("0.01") BigDecimal maxScore,
        @DecimalMin("0.01") BigDecimal weight,
        @Min(1) Integer estimatedTimeSeconds,
        @Size(max = 200) String source,
        boolean aiGenerated,
        @Valid @Size(max = 26) List<QuestionOptionRequest> options,
        @Size(max = 30) List<@Size(max = 80) String> tags,
        @Size(max = 30) List<@Size(max = 150) String> prerequisites,
        @Size(max = 20) List<UUID> secondarySkillIds) {}
