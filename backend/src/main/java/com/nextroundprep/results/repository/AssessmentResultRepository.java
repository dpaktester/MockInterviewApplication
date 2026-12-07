package com.nextroundprep.results.repository;

import com.nextroundprep.results.entity.AssessmentResult;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssessmentResultRepository extends JpaRepository<AssessmentResult, UUID> {

    Optional<AssessmentResult> findBySessionId(UUID sessionId);

    @Query(
            """
            select distinct r from AssessmentResult r
              left join fetch r.skillScores ss
              left join fetch ss.skill
              join fetch r.session
            where r.session.id = :sessionId
            """)
    Optional<AssessmentResult> findDetailBySessionId(@Param("sessionId") UUID sessionId);

    /**
     * Every scored attempt by one candidate, oldest first, for the progress
     * chart. Ordering by {@code computedAt} rather than session creation keeps
     * a recomputed older session in its original place on the timeline.
     */
    @Query(
            """
            select r from AssessmentResult r
              join fetch r.session s
            where s.candidate.id = :candidateId
            order by r.computedAt asc
            """)
    List<AssessmentResult> historyForCandidate(@Param("candidateId") UUID candidateId);
}
