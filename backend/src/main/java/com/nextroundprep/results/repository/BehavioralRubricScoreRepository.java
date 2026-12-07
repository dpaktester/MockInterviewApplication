package com.nextroundprep.results.repository;

import com.nextroundprep.results.entity.BehavioralRubricScore;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BehavioralRubricScoreRepository
        extends JpaRepository<BehavioralRubricScore, UUID> {

    @Query(
            """
            select s from BehavioralRubricScore s
              join fetch s.rubric
            where s.candidateAnswer.id = :answerId
            """)
    List<BehavioralRubricScore> findByAnswerId(@Param("answerId") UUID answerId);

    Optional<BehavioralRubricScore> findByCandidateAnswerIdAndRubricId(
            UUID candidateAnswerId, UUID rubricId);

    /** Every rubric score in a session, used when the behavioral section is totalled. */
    @Query(
            """
            select s from BehavioralRubricScore s
              join fetch s.rubric
              join fetch s.candidateAnswer a
            where a.session.id = :sessionId
            """)
    List<BehavioralRubricScore> findBySessionId(@Param("sessionId") UUID sessionId);
}
