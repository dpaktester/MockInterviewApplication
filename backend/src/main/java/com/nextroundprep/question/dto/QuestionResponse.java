package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionPrerequisite;
import com.nextroundprep.question.entity.QuestionTag;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.entity.ReviewStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The full question, answer key included.
 *
 * <p>Only ever returned to an administrator, or to the question's own author
 * while it is still theirs to edit.
 */
@Schema(description = "Full question including answer key — authors and administrators only")
public record QuestionResponse(
        UUID id,
        String publicRef,
        String questionText,
        QuestionType questionType,
        UUID primarySkillId,
        String primarySkillCode,
        String primarySkillName,
        UUID jobFamilyId,
        String jobFamilyName,
        String topic,
        String subtopic,
        int minExperienceMonths,
        Integer maxExperienceMonths,
        String seniorityBand,
        Difficulty difficulty,
        String expectedAnswer,
        String rubricJson,
        String explanation,
        BigDecimal maxScore,
        BigDecimal weight,
        int estimatedTimeSeconds,
        String source,
        UUID authorUserId,
        String authorName,
        ReviewStatus reviewStatus,
        String rejectionReason,
        Instant approvedAt,
        int version,
        boolean active,
        Instant archivedAt,
        boolean aiGenerated,
        UUID importBatchId,
        List<QuestionOptionResponse> options,
        List<String> tags,
        List<String> prerequisites,
        List<UUID> secondarySkillIds,
        Instant createdAt,
        Instant updatedAt) {

    public static QuestionResponse from(Question q) {
        return new QuestionResponse(
                q.getId(),
                q.getPublicRef(),
                q.getQuestionText(),
                q.getQuestionType(),
                q.getPrimarySkill().getId(),
                q.getPrimarySkill().getCode(),
                q.getPrimarySkill().getName(),
                q.getJobFamily() == null ? null : q.getJobFamily().getId(),
                q.getJobFamily() == null ? null : q.getJobFamily().getName(),
                q.getTopic(),
                q.getSubtopic(),
                q.getMinExperienceMonths(),
                q.getMaxExperienceMonths(),
                q.getSeniorityBand(),
                q.getDifficulty(),
                q.getExpectedAnswer(),
                q.getRubricJson(),
                q.getExplanation(),
                q.getMaxScore(),
                q.getWeight(),
                q.getEstimatedTimeSeconds(),
                q.getSource(),
                q.getAuthor() == null ? null : q.getAuthor().getId(),
                q.getAuthor() == null ? null : q.getAuthor().getFullName(),
                q.getReviewStatus(),
                q.getRejectionReason(),
                q.getApprovedAt(),
                q.getVersion(),
                q.isActive(),
                q.getArchivedAt(),
                q.isAiGenerated(),
                q.getImportBatchId(),
                q.getOptions().stream().map(QuestionOptionResponse::from).toList(),
                q.getTags().stream().map(QuestionTag::getTag).sorted().toList(),
                q.getPrerequisites().stream().map(QuestionPrerequisite::getPrerequisite).sorted().toList(),
                q.getSecondarySkills().stream().map(s -> s.getSkill().getId()).toList(),
                q.getCreatedAt(),
                q.getUpdatedAt());
    }

    /** Projection for list screens: skips the children and the answer key. */
    public static QuestionResponse summary(Question q) {
        return new QuestionResponse(
                q.getId(),
                q.getPublicRef(),
                q.getQuestionText(),
                q.getQuestionType(),
                q.getPrimarySkill().getId(),
                q.getPrimarySkill().getCode(),
                q.getPrimarySkill().getName(),
                q.getJobFamily() == null ? null : q.getJobFamily().getId(),
                q.getJobFamily() == null ? null : q.getJobFamily().getName(),
                q.getTopic(),
                q.getSubtopic(),
                q.getMinExperienceMonths(),
                q.getMaxExperienceMonths(),
                q.getSeniorityBand(),
                q.getDifficulty(),
                null,
                null,
                null,
                q.getMaxScore(),
                q.getWeight(),
                q.getEstimatedTimeSeconds(),
                q.getSource(),
                q.getAuthor() == null ? null : q.getAuthor().getId(),
                q.getAuthor() == null ? null : q.getAuthor().getFullName(),
                q.getReviewStatus(),
                q.getRejectionReason(),
                q.getApprovedAt(),
                q.getVersion(),
                q.isActive(),
                q.getArchivedAt(),
                q.isAiGenerated(),
                q.getImportBatchId(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                q.getCreatedAt(),
                q.getUpdatedAt());
    }
}
