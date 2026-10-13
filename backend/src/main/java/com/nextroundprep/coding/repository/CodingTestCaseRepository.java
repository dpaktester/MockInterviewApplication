package com.nextroundprep.coding.repository;

import com.nextroundprep.coding.entity.CodingTestCase;
import com.nextroundprep.coding.entity.TestCaseVisibility;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CodingTestCaseRepository extends JpaRepository<CodingTestCase, UUID> {

    /**
     * Candidate-facing: PUBLIC cases only. The visibility predicate is in SQL
     * rather than in a Java filter so a mapping mistake downstream cannot leak
     * hidden cases.
     */
    @Query(
            """
            select t from CodingTestCase t
            where t.challenge.id = :challengeId
              and t.visibility = com.nextroundprep.coding.entity.TestCaseVisibility.PUBLIC
            order by t.displayOrder asc
            """)
    List<CodingTestCase> findPublicByChallengeId(@Param("challengeId") UUID challengeId);

    /** Grading path. Never reachable from a candidate-facing controller method. */
    @Query(
            """
            select t from CodingTestCase t
            where t.challenge.id = :challengeId
            order by t.visibility asc, t.displayOrder asc
            """)
    List<CodingTestCase> findAllByChallengeId(@Param("challengeId") UUID challengeId);

    long countByChallengeIdAndVisibility(UUID challengeId, TestCaseVisibility visibility);
}
