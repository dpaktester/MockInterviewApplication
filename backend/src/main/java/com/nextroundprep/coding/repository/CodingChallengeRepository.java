package com.nextroundprep.coding.repository;

import com.nextroundprep.coding.entity.CodingChallenge;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CodingChallengeRepository extends JpaRepository<CodingChallenge, UUID> {

    /** Loads the challenge with its languages, for the IDE dropdown. */
    @Query(
            """
            select distinct c from CodingChallenge c
              left join fetch c.languages
              join fetch c.question
            where c.id = :id
            """)
    Optional<CodingChallenge> findDetailById(@Param("id") UUID id);

    /** Loads the challenge attached to a question, with languages. */
    @Query(
            """
            select distinct c from CodingChallenge c
              left join fetch c.languages
              join fetch c.question q
            where q.id = :questionId
            """)
    Optional<CodingChallenge> findByQuestionId(@Param("questionId") UUID questionId);
}
