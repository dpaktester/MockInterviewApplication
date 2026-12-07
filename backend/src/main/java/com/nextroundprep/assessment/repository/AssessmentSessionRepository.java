package com.nextroundprep.assessment.repository;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.SessionStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AssessmentSessionRepository extends JpaRepository<AssessmentSession, UUID> {

    @EntityGraph(attributePaths = {"candidate", "jobRole", "sections"})
    @Query("select s from AssessmentSession s where s.id = :id")
    Optional<AssessmentSession> findDetailById(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"jobRole"})
    Page<AssessmentSession> findByCandidateIdOrderByCreatedAtDesc(UUID candidateId, Pageable pageable);

    @Query(
            value =
                    """
            select s from AssessmentSession s
            where (:candidateId is null or s.candidate.id = :candidateId)
              and (:status is null or s.status = :status)
              and (:organizationId is null or s.organizationId = :organizationId)
            """,
            countQuery =
                    """
            select count(s) from AssessmentSession s
            where (:candidateId is null or s.candidate.id = :candidateId)
              and (:status is null or s.status = :status)
              and (:organizationId is null or s.organizationId = :organizationId)
            """)
    Page<AssessmentSession> search(
            @Param("candidateId") UUID candidateId,
            @Param("status") SessionStatus status,
            @Param("organizationId") UUID organizationId,
            Pageable pageable);

    /**
     * Every question this candidate has already been served, in any session.
     *
     * <p>Used to avoid repeating a question across interviews unless an
     * administrator has explicitly allowed reuse.
     */
    @Query(
            """
            select aq.question.id from AssessmentQuestion aq
            where aq.session.candidate.id = :candidateId
            """)
    java.util.List<UUID> findQuestionIdsSeenByCandidate(@Param("candidateId") UUID candidateId);

    long countByCandidateIdAndStatus(UUID candidateId, SessionStatus status);

    long countByStatus(SessionStatus status);
}
