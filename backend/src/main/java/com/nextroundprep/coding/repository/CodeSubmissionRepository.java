package com.nextroundprep.coding.repository;

import com.nextroundprep.coding.entity.CodeSubmission;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CodeSubmissionRepository extends JpaRepository<CodeSubmission, UUID> {

    @Query(
            """
            select distinct s from CodeSubmission s
              left join fetch s.results
              join fetch s.challenge
              join fetch s.candidate
            where s.id = :id
            """)
    Optional<CodeSubmission> findDetailById(@Param("id") UUID id);

    /** Submission history for one candidate on one challenge, newest first. */
    @Query(
            """
            select s from CodeSubmission s
            where s.candidate.id = :candidateId
              and s.challenge.id = :challengeId
            order by s.createdAt desc
            """)
    Page<CodeSubmission> history(
            @Param("candidateId") UUID candidateId,
            @Param("challengeId") UUID challengeId,
            Pageable pageable);

    /**
     * The scored submissions for a session, used when the assessment is
     * graded. Only SUBMIT attempts count.
     */
    @Query(
            """
            select distinct s from CodeSubmission s
              left join fetch s.results
            where s.session.id = :sessionId
              and s.kind = com.nextroundprep.coding.entity.SubmissionKind.SUBMIT
            order by s.createdAt asc
            """)
    List<CodeSubmission> findScoredBySessionId(@Param("sessionId") UUID sessionId);

    /** The candidate's latest scoring attempt for one served question. */
    @Query(
            """
            select s from CodeSubmission s
            where s.assessmentQuestion.id = :assessmentQuestionId
              and s.kind = com.nextroundprep.coding.entity.SubmissionKind.SUBMIT
            order by s.createdAt desc
            """)
    List<CodeSubmission> findSubmitsForAssessmentQuestion(
            @Param("assessmentQuestionId") UUID assessmentQuestionId);
}
