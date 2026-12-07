package com.nextroundprep.admin.service;

import com.nextroundprep.admin.dto.PlatformStatsResponse;
import com.nextroundprep.admin.dto.SkillCoverageView;
import com.nextroundprep.assessment.entity.SessionStatus;
import com.nextroundprep.assessment.repository.AssessmentSessionRepository;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.coding.repository.CodeSubmissionRepository;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aggregates the administrator dashboard numbers.
 *
 * <p>Everything here is a count or a code. A platform overview that leaked
 * candidate identities would be a privacy regression dressed up as
 * convenience.
 */
@Service
public class PlatformStatsService {

    private static final int WEAKEST_COVERAGE_LIMIT = 10;

    private final UserRepository users;
    private final QuestionRepository questions;
    private final AssessmentSessionRepository sessions;
    private final CodeSubmissionRepository submissions;
    private final SkillRepository skills;
    private final com.nextroundprep.audit.repository.AuditEventRepository auditEvents;

    public PlatformStatsService(
            UserRepository users,
            QuestionRepository questions,
            AssessmentSessionRepository sessions,
            CodeSubmissionRepository submissions,
            SkillRepository skills,
            com.nextroundprep.audit.repository.AuditEventRepository auditEvents) {
        this.users = users;
        this.questions = questions;
        this.sessions = sessions;
        this.submissions = submissions;
        this.skills = skills;
        this.auditEvents = auditEvents;
    }

    @Transactional(readOnly = true)
    public PlatformStatsResponse snapshot() {
        Map<String, Long> usersByRole = new LinkedHashMap<>();
        for (RoleCode role : RoleCode.values()) {
            usersByRole.put(role.name(), users.countByRole(role));
        }

        Map<String, Long> questionsByStatus = new LinkedHashMap<>();
        for (ReviewStatus status : ReviewStatus.values()) {
            questionsByStatus.put(status.name(), questions.countByReviewStatus(status));
        }

        Map<String, Long> sessionsByStatus = new LinkedHashMap<>();
        long totalSessions = 0;
        for (SessionStatus status : SessionStatus.values()) {
            long count = sessions.countByStatus(status);
            sessionsByStatus.put(status.name(), count);
            totalSessions += count;
        }

        return new PlatformStatsResponse(
                users.count(),
                usersByRole,
                questions.count(),
                questionsByStatus,
                totalSessions,
                sessionsByStatus,
                sessionsByStatus.getOrDefault(SessionStatus.COMPLETED.name(), 0L)
                        + sessionsByStatus.getOrDefault(SessionStatus.SUBMITTED.name(), 0L),
                submissions.count(),
                weakestCoverage(),
                auditEvents.countSince(Instant.now().minus(Duration.ofHours(24))));
    }

    /**
     * The skills with the fewest approved questions.
     *
     * <p>Skills with no approved questions at all are the interesting case —
     * they are the ones that will make the selection engine fail — so the
     * list is built from every skill rather than only from skills that
     * already appear in the question bank.
     */
    private List<SkillCoverageView> weakestCoverage() {
        Map<UUID, Long> approvedBySkill = new HashMap<>();
        for (QuestionRepository.CoverageRow row : questions.countApprovedBySkillAndDifficulty()) {
            approvedBySkill.merge(row.getSkillId(), row.getTotal(), Long::sum);
        }

        return skills.findAll().stream()
                .filter(Skill::isActive)
                .map(
                        skill ->
                                new SkillCoverageView(
                                        skill.getCode(),
                                        skill.getName(),
                                        approvedBySkill.getOrDefault(skill.getId(), 0L)))
                .sorted(
                        Comparator.comparingLong(SkillCoverageView::approvedQuestions)
                                .thenComparing(SkillCoverageView::skillName))
                .limit(WEAKEST_COVERAGE_LIMIT)
                .toList();
    }
}
