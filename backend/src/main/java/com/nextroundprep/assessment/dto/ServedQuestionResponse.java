package com.nextroundprep.assessment.dto;

import com.nextroundprep.assessment.entity.AssessmentQuestion;
import com.nextroundprep.assessment.entity.AssessmentQuestionStatus;
import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionOption;
import com.nextroundprep.question.entity.QuestionType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A served question as the candidate is allowed to see it.
 *
 * <p>A structurally separate record from the authoring view rather than the
 * same record with nulled fields: there is then no code path by which an
 * answer key can reach a candidate, even by mistake.
 */
public record ServedQuestionResponse(
        UUID assessmentQuestionId,
        UUID sectionId,
        SectionType sectionType,
        int displayOrder,
        String publicRef,
        String questionText,
        QuestionType questionType,
        Difficulty difficulty,
        String topic,
        String subtopic,
        String skillName,
        BigDecimal maxScore,
        int estimatedTimeSeconds,
        AssessmentQuestionStatus status,
        List<ServedOption> options,
        SavedAnswer savedAnswer,
        /**
         * The coding challenge to open in the IDE, for a question that has
         * one.
         *
         * <p>Carried here rather than looked up by the client: the served
         * question deliberately does not expose the underlying question id,
         * so without this the runner would have no way to reach
         * {@code /coding/challenges/{id}} at all. It is an identifier only —
         * the challenge endpoint still decides what the candidate may see,
         * and hidden test cases never travel either way.
         */
        UUID codingChallengeId) {

    /** An option with no {@code correct} flag. */
    public record ServedOption(UUID id, String label, String text, int displayOrder) {}

    /** What the candidate has already entered, for resuming. */
    public record SavedAnswer(
            String answerText,
            Boolean booleanAnswer,
            List<UUID> selectedOptionIds,
            int timeSpentSeconds) {}

    public static ServedQuestionResponse from(AssessmentQuestion served, CandidateAnswer answer) {
        return from(served, answer, null);
    }

    public static ServedQuestionResponse from(
            AssessmentQuestion served, CandidateAnswer answer, UUID codingChallengeId) {
        Question question = served.getQuestion();
        List<ServedOption> options = new ArrayList<>();
        List<QuestionOption> source = new ArrayList<>(question.getOptions());
        source.sort(Comparator.comparingInt(QuestionOption::getDisplayOrder));
        for (QuestionOption option : source) {
            options.add(
                    new ServedOption(
                            option.getId(),
                            option.getLabel(),
                            option.getText(),
                            option.getDisplayOrder()));
        }
        SavedAnswer saved =
                answer == null
                        ? null
                        : new SavedAnswer(
                                answer.getAnswerText(),
                                answer.getBooleanAnswer(),
                                answer.selectedOptionIds(),
                                answer.getTimeSpentSeconds());
        return new ServedQuestionResponse(
                served.getId(),
                served.getSection().getId(),
                served.getSection().getSectionType(),
                served.getDisplayOrder(),
                question.getPublicRef(),
                question.getQuestionText(),
                question.getQuestionType(),
                served.getAssignedDifficulty(),
                question.getTopic(),
                question.getSubtopic(),
                question.getPrimarySkill() == null ? null : question.getPrimarySkill().getName(),
                served.getMaxScore(),
                question.getEstimatedTimeSeconds(),
                served.getStatus(),
                options,
                saved,
                codingChallengeId);
    }
}
