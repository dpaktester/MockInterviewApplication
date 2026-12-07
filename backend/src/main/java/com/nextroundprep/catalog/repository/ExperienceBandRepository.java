package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.ExperienceBand;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ExperienceBandRepository extends JpaRepository<ExperienceBand, UUID> {

    Optional<ExperienceBand> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select count(b) > 0 from ExperienceBand b where b.code = :code and b.id <> :excludedId")
    boolean existsByCodeAndIdNot(@Param("code") String code, @Param("excludedId") UUID excludedId);

    /** Ordered by lower bound, which is also the natural seniority order. */
    @Query(
            "select b from ExperienceBand b where (:activeOnly = false or b.active = true)"
                    + " order by b.minMonths, b.displayOrder")
    List<ExperienceBand> findAllOrdered(@Param("activeOnly") boolean activeOnly);

    /**
     * The band covering {@code totalMonths}, applying the half-open rule
     * {@code min <= total < max}.
     *
     * <p>Evaluated in SQL rather than by streaming every band through {@link
     * ExperienceBand#covers} so that the lookup stays a single indexed read as
     * the band list grows, and so overlapping bands produce the lowest match
     * deterministically instead of whichever row iterated first.
     */
    @Query(
            """
            select b from ExperienceBand b
            where b.active = true
              and b.minMonths <= :totalMonths
              and (b.maxMonths is null or b.maxMonths > :totalMonths)
            order by b.minMonths desc
            """)
    List<ExperienceBand> findCandidatesFor(@Param("totalMonths") int totalMonths);
}
