package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.Skill;
import java.util.Collection;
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
public interface SkillRepository extends JpaRepository<Skill, UUID> {

    Optional<Skill> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select count(s) > 0 from Skill s where s.code = :code and s.id <> :excludedId")
    boolean existsByCodeAndIdNot(@Param("code") String code, @Param("excludedId") UUID excludedId);

    boolean existsByCategoryId(UUID categoryId);

    List<Skill> findByIdIn(Collection<UUID> ids);

    @EntityGraph(attributePaths = {"category", "aliases"})
    @Query("select s from Skill s where s.id = :id")
    Optional<Skill> findByIdWithDetails(@Param("id") UUID id);

    /**
     * Resolves a free-text token — from a résumé or job description — to a
     * skill, matching either the canonical name, the code, or any registered
     * alias. All comparisons are lower-cased so they hit the functional
     * indexes rather than scanning.
     */
    @Query(
            """
            select distinct s from Skill s
            left join s.aliases a
            where s.active = true
              and (lower(s.name) = lower(:token)
                   or lower(s.code) = lower(:token)
                   or lower(a.alias) = lower(:token))
            """)
    List<Skill> findByNameOrAlias(@Param("token") String token);

    /** Every active skill with its category, for bank coverage reporting. */
    @EntityGraph(attributePaths = "category")
    @Query("select s from Skill s where s.active = true order by s.category.name, s.name")
    List<Skill> findAllActiveWithCategory();

    /**
     * Every active skill with its aliases, for résumé and job-description
     * matching.
     *
     * <p>Fetched in one query because the matcher walks every skill's aliases
     * for every document; lazy loading here would be one select per skill.
     */
    @EntityGraph(attributePaths = "aliases")
    @Query("select distinct s from Skill s where s.active = true order by s.name")
    List<Skill> findAllActiveWithAliases();

    @EntityGraph(attributePaths = "category")
    @Query(
            """
            select s from Skill s
            where (:categoryId is null or s.category.id = :categoryId)
              and (:activeOnly = false or s.active = true)
              and (coalesce(:search, '') = '' or lower(s.name) like lower(concat('%', coalesce(:search, ''), '%'))
                   or lower(s.code) like lower(concat('%', coalesce(:search, ''), '%')))
            """)
    Page<Skill> search(
            @Param("categoryId") UUID categoryId,
            @Param("activeOnly") boolean activeOnly,
            @Param("search") String search,
            Pageable pageable);
}
