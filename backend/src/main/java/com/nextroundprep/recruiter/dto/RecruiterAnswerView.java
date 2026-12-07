package com.nextroundprep.recruiter.dto;

import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One answer as a reviewer sees it.
 *
 * <p>This view exists because rubric scoring is keyed on the answer id
 * ({@code PUT /api/v1/answers/{answerId}/rubric-scores}) and nothing else in
 * the API ever hands that id out — the candidate-facing DTOs deliberately
 * expose only the assessment-question id. Without this endpoint the manual
 * review workflow is unreachable from any client.
 *
 * <p>Unlike the candidate's view it carries the model answer, because the
 * reviewer is expected to judge the response against it.
 *
 * @param answerId the id to post rubric scores against
 */
public record RecruiterAnswerView(
        UUID answerId,
        UUID assessmentQuestionId,
        int displayOrder,
        String publicRef,
        String questionText,
        QuestionType questionType,
        String section,
        String expectedAnswer,
        String rubricJson,
        String answerText,
        Boolean booleanAnswer,
        Boolean correct,
        BigDecimal awardedScore,
        BigDecimal maxScore,
        boolean autoScored,
        String evaluationSource,
        String evaluatorNotes,
        boolean requiresHumanReview,
        int timeSpentSeconds,
        Instant answeredAt) {

    public static RecruiterAnswerView of(CandidateAnswer answer) {
        Question question = answer.getAssessmentQuestion().getQuestion();
        return new RecruiterAnswerView(
                answer.getId(),
                answer.getAssessmentQuestion().getId(),
                answer.getAssessmentQuestion().getDisplayOrder(),
                question.getPublicRef(),
                question.getQuestionText(),
                question.getQuestionType(),
                answer.getAssessmentQuestion().getSection() == null
                        ? null
                        : answer.getAssessmentQuestion().getSection().getSectionType().name(),
                question.getExpectedAnswer(),
                question.getRubricJson(),
                answer.getAnswerText(),
                answer.getBooleanAnswer(),
                answer.getCorrect(),
                answer.getAwardedScore(),
                answer.getMaxScore(),
                answer.isAutoScored(),
                answer.getEvaluationSource() == null ? null : answer.getEvaluationSource().name(),
                answer.getEvaluatorNotes(),
                answer.isRequiresHumanReview(),
                answer.getTimeSpentSeconds(),
                answer.getAnsweredAt());
    }
}
