package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionPrerequisite;
import com.nextroundprep.question.entity.QuestionType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * A question as it is allowed to reach a candidate's browser.
 *
 * <p>Deliberately a distinct type with no answer-key fields at all. The
 * spec's rule — "hidden test cases and reference answers must never be sent
 * to the candidate's browser" — is enforced structurally here rather than by
 * remembering to null fields out at every call site.
 */
@Schema(description = "Candidate-facing question with all answer-key material removed")
public record CandidateQuestionView(
        UUID id,
        String publicRef,
        String questionText,
        QuestionType questionType,
        String primarySkillName,
        String topic,
        String subtopic,
        Difficulty difficulty,
        BigDecimal maxScore,
        int estimatedTimeSeconds,
        List<String> prerequisites,
        List<CandidateOptionView> options) {

    public static CandidateQuestionView from(Question q) {
        return new CandidateQuestionView(
                q.getId(),
                q.getPublicRef(),
                q.getQuestionText(),
                q.getQuestionType(),
                q.getPrimarySkill().getName(),
                q.getTopic(),
                q.getSubtopic(),
                q.getDifficulty(),
                q.getMaxScore(),
                q.getEstimatedTimeSeconds(),
                q.getPrerequisites().stream().map(QuestionPrerequisite::getPrerequisite).sorted().toList(),
                q.getOptions().stream().map(CandidateOptionView::from).toList());
    }
}
