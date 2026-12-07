package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.SkillAlias;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SkillAliasRepository extends JpaRepository<SkillAlias, UUID> {

    /**
     * Finds any existing owner of an alias, case-insensitively.
     *
     * <p>Backs the application-level check for {@code
     * uq_skill_aliases_alias_lower}: an alias that resolved to two skills
     * would make résumé matching non-deterministic, so the conflict is
     * reported as a readable error rather than a constraint violation.
     */
    @Query("select a from SkillAlias a where lower(a.alias) = lower(:alias)")
    Optional<SkillAlias> findByAliasIgnoreCase(@Param("alias") String alias);
}
