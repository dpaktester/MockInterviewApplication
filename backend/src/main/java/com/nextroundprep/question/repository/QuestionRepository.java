package com.nextroundprep.question.repository;

import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.ReviewStatus;
import java.util.List;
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
public interface QuestionRepository extends JpaRepository<Question, UUID> {

    @EntityGraph(attributePaths = {"primarySkill", "primarySkill.category", "jobFamily", "author"})
    @Query("select q from Question q where q.id = :id")
    Optional<Question> findDetailById(@Param("id") UUID id);

    boolean existsByPublicRef(String publicRef);

    /**
     * Application-level duplicate detection.
     *
     * <p>The database also has a partial unique index, but that index is
     * PostgreSQL-only; this check is what makes duplicate detection behave
     * identically on the H2 test profile and what lets the import report a
     * duplicate as a row-level error instead of a constraint violation.
     */
    @Query(
            """
            select q from Question q
            where q.primarySkill.id = :skillId
              and q.contentHash = :contentHash
              and q.archivedAt is null
            """)
    List<Question> findActiveDuplicates(
            @Param("skillId") UUID skillId, @Param("contentHash") String contentHash);

    /**
     * The administrator's filtered question list.
     *
     * <p>Every filter is optional and null-tolerant so one query serves the
     * whole search screen rather than a combinatorial pile of finders.
     */
    @Query(
            value =
                    """
            select q from Question q
            where (:search is null or lower(q.questionText) like lower(concat('%', :search, '%'))
                   or lower(q.publicRef) = lower(:search))
              and (:skillId is null or q.primarySkill.id = :skillId
                   or exists (select qs.id from QuestionSkill qs
                              where qs.question = q and qs.skill.id = :skillId))
              and (:jobFamilyId is null or q.jobFamily.id = :jobFamilyId)
              and (:difficulty is null or q.difficulty = :difficulty)
              and (:reviewStatus is null or q.reviewStatus = :reviewStatus)
              and (:authorId is null or q.author.id = :authorId)
              and (:activeOnly = false or (q.active = true and q.archivedAt is null))
            """,
            countQuery =
                    """
            select count(q) from Question q
            where (:search is null or lower(q.questionText) like lower(concat('%', :search, '%'))
                   or lower(q.publicRef) = lower(:search))
              and (:skillId is null or q.primarySkill.id = :skillId
                   or exists (select qs.id from QuestionSkill qs
                              where qs.question = q and qs.skill.id = :skillId))
              and (:jobFamilyId is null or q.jobFamily.id = :jobFamilyId)
              and (:difficulty is null or q.difficulty = :difficulty)
              and (:reviewStatus is null or q.reviewStatus = :reviewStatus)
              and (:authorId is null or q.author.id = :authorId)
              and (:activeOnly = false or (q.active = true and q.archivedAt is null))
            """)
    Page<Question> search(
            @Param("search") String search,
            @Param("skillId") UUID skillId,
            @Param("jobFamilyId") UUID jobFamilyId,
            @Param("difficulty") Difficulty difficulty,
            @Param("reviewStatus") ReviewStatus reviewStatus,
            @Param("authorId") UUID authorId,
            @Param("activeOnly") boolean activeOnly,
            Pageable pageable);

    /**
     * Approved, active questions for a skill within an experience window.
     *
     * <p>The selection path used by the interview engine. Ordering is left to
     * the caller because the engine shuffles with a seeded random rather than
     * relying on database order.
     */
    @Query(
            """
            select q from Question q
            where q.primarySkill.id in :skillIds
              and q.reviewStatus = com.nextroundprep.question.entity.ReviewStatus.APPROVED
              and q.active = true
              and q.archivedAt is null
              and q.minExperienceMonths <= :totalMonths
              and (q.maxExperienceMonths is null or q.maxExperienceMonths > :totalMonths)
              and (:difficulty is null or q.difficulty = :difficulty)
              and q.questionType in :types
            """)
    List<Question> findSelectable(
            @Param("skillIds") List<UUID> skillIds,
            @Param("totalMonths") int totalMonths,
            @Param("difficulty") Difficulty difficulty,
            @Param("types") List<com.nextroundprep.question.entity.QuestionType> types);

    /** Approved questions for a skill and section without an experience filter. */
    @Query(
            """
            select q from Question q
            where q.primarySkill.id in :skillIds
              and q.reviewStatus = com.nextroundprep.question.entity.ReviewStatus.APPROVED
              and q.active = true
              and q.archivedAt is null
              and (:difficulty is null or q.difficulty = :difficulty)
              and q.questionType in :types
            """)
    List<Question> findSelectableAtAnyExperience(
            @Param("skillIds") List<UUID> skillIds,
            @Param("difficulty") Difficulty difficulty,
            @Param("types") List<com.nextroundprep.question.entity.QuestionType> types);

    /**
     * Follow-up practice for a result's weak areas.
     *
     * <p>Excludes anything already served in the session: suggesting a
     * question the candidate just saw is not practice, and it leaks which
     * answers were wrong.
     */
    @Query(
            """
            select q from Question q
            where q.reviewStatus = com.nextroundprep.question.entity.ReviewStatus.APPROVED
              and q.active = true
              and q.archivedAt is null
              and q.id not in :excludedIds
              and (q.primarySkill.id in :skillIds or lower(q.topic) in :topics)
            order by q.difficulty asc, q.publicRef asc
            """)
    List<Question> findPracticeSuggestions(
            @Param("skillIds") List<UUID> skillIds,
            @Param("topics") List<String> topics,
            @Param("excludedIds") List<UUID> excludedIds,
            Pageable pageable);

    /** Approved question counts per skill, for the coverage report. */    @Query(
            """
            select q.primarySkill.id as skillId, q.difficulty as difficulty, count(q) as total
            from Question q
            where q.reviewStatus = com.nextroundprep.question.entity.ReviewStatus.APPROVED
              and q.active = true
              and q.archivedAt is null
            group by q.primarySkill.id, q.difficulty
            """)
    List<CoverageRow> countApprovedBySkillAndDifficulty();

    long countByReviewStatus(ReviewStatus reviewStatus);

    /** Projection for {@link #countApprovedBySkillAndDifficulty()}. */
    interface CoverageRow {
        UUID getSkillId();

        Difficulty getDifficulty();

        long getTotal();
    }
}
