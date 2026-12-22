package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.Technology;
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
public interface TechnologyRepository extends JpaRepository<Technology, UUID> {

    Optional<Technology> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select count(t) > 0 from Technology t where t.code = :code and t.id <> :excludedId")
    boolean existsByCodeAndIdNot(@Param("code") String code, @Param("excludedId") UUID excludedId);

    @EntityGraph(attributePaths = "skill")
    @Query(
            """
            select t from Technology t
            where (:skillId is null or t.skill.id = :skillId)
              and (:activeOnly = false or t.active = true)
              and (coalesce(:search, '') = '' or lower(t.name) like lower(concat('%', coalesce(:search, ''), '%'))
                   or lower(t.code) like lower(concat('%', coalesce(:search, ''), '%')))
            """)
    Page<Technology> search(
            @Param("skillId") UUID skillId,
            @Param("activeOnly") boolean activeOnly,
            @Param("search") String search,
            Pageable pageable);

    @EntityGraph(attributePaths = "skill")
    @Query("select t from Technology t where t.id = :id")
    Optional<Technology> findByIdWithSkill(@Param("id") UUID id);

    @Query("select t from Technology t where t.skill.id = :skillId and t.active = true order by t.name")
    List<Technology> findActiveBySkill(@Param("skillId") UUID skillId);
}
