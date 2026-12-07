package com.nextroundprep.assessment.service;

import com.nextroundprep.assessment.entity.AssessmentQuestion;
import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.assessment.entity.CandidateAnswerOption;
import com.nextroundprep.assessment.entity.EvaluationSource;
import com.nextroundprep.assessment.repository.CandidateAnswerRepository;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionOption;
import com.nextroundprep.question.entity.QuestionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Marks the parts of an interview a machine can mark.
 *
 * <p>Objective questions are scored here and now. Coding and free-text
 * answers are left flagged for human or runner evaluation rather than guessed
 * at, because a wrong automatic score is worse than an absent one.
 */
@Service
public class ScoringService {

    private static final Logger log = LoggerFactory.getLogger(ScoringService.class);

    private final CandidateAnswerRepository answers;

    public ScoringService(CandidateAnswerRepository answers) {
        this.answers = answers;
    }

    /** Scores every objective answer in the session. */
    @Transactional
    public void scoreSession(AssessmentSession session) {
        boolean negativeMarking =
                session.getTemplate() != null && session.getTemplate().isNegativeMarking();
        BigDecimal penaltyFactor =
                session.getTemplate() == null
                        ? BigDecimal.ZERO
                        : session.getTemplate().getNegativeMarkingFactor();

        Map<UUID, CandidateAnswer> byQuestion =
                answers.findBySessionId(session.getId()).stream()
                        .collect(
                                Collectors.toMap(
                                        a -> a.getAssessmentQuestion().getId(), a -> a, (a, b) -> a));

        for (AssessmentQuestion served : session.getQuestions()) {
            CandidateAnswer answer = byQuestion.get(served.getId());
            if (answer == null) {
                continue;
            }
            score(served, answer, negativeMarking, penaltyFactor);
            answers.save(answer);
        }
        log.debug("Scored {} answer(s) for session {}", byQuestion.size(), session.getId());
    }

    private void score(
            AssessmentQuestion served,
            CandidateAnswer answer,
            boolean negativeMarking,
            BigDecimal penaltyFactor) {

        Question question = served.getQuestion();
        QuestionType type = question.getQuestionType();
        answer.setMaxScore(served.getMaxScore());

        if (!type.isChoiceBased()) {
            // Left for the code runner (phase 4) or a human reviewer. The
            // source stays NONE because nothing has evaluated it yet.
            answer.setAutoScored(false);
            answer.setRequiresHumanReview(true);
            answer.setEvaluationSource(EvaluationSource.NONE);
            return;
        }

        if (!answer.isAttempted()) {
            // An unattempted question is never penalised: negative marking is
            // meant to discourage guessing, not to punish running out of time.
            answer.setCorrect(false);
            answer.setAwardedScore(BigDecimal.ZERO);
            answer.setAutoScored(true);
            answer.setRequiresHumanReview(false);
            answer.setEvaluationSource(EvaluationSource.AUTO_OBJECTIVE);
            return;
        }

        boolean correct = isCorrect(question, answer);
        BigDecimal awarded;
        if (correct) {
            awarded = served.getMaxScore();
        } else if (negativeMarking) {
            awarded = served.getMaxScore().multiply(penaltyFactor).negate();
        } else {
            awarded = BigDecimal.ZERO;
        }

        answer.setCorrect(correct);
        answer.setAwardedScore(awarded.setScale(2, RoundingMode.HALF_UP));
        answer.setAutoScored(true);
        answer.setRequiresHumanReview(false);
        answer.setEvaluationSource(EvaluationSource.AUTO_OBJECTIVE);
    }

    /**
     * Exact-set comparison for choice questions.
     *
     * <p>Partial credit is deliberately not awarded on multi-select: a
     * candidate who ticks every option would otherwise score well without
     * knowing anything.
     */
    private boolean isCorrect(Question question, CandidateAnswer answer) {
        if (question.getQuestionType() == QuestionType.TRUE_FALSE
                && question.getOptions().isEmpty()) {
            // True/false may be stored as a plain boolean with no options.
            return answer.getBooleanAnswer() != null
                    && answer.getBooleanAnswer().equals(expectedBoolean(question));
        }

        Set<UUID> expected =
                question.getOptions().stream()
                        .filter(QuestionOption::isCorrect)
                        .map(QuestionOption::getId)
                        .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<UUID> given =
                answer.getSelectedOptions().stream()
                        .map(CandidateAnswerOption::getOption)
                        .map(QuestionOption::getId)
                        .collect(Collectors.toCollection(LinkedHashSet::new));
        return !expected.isEmpty() && expected.equals(given);
    }

    private Boolean expectedBoolean(Question question) {
        String expected = question.getExpectedAnswer();
        if (expected == null) {
            return null;
        }
        String normalized = expected.trim().toLowerCase();
        if (List.of("true", "yes", "t", "y", "1").contains(normalized)) {
            return Boolean.TRUE;
        }
        if (List.of("false", "no", "f", "n", "0").contains(normalized)) {
            return Boolean.FALSE;
        }
        return null;
    }
}
