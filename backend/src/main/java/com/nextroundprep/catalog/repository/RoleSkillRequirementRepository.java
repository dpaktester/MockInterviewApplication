package com.nextroundprep.catalog.repository;

import com.nextroundprep.catalog.entity.RoleSkillRequirement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface RoleSkillRequirementRepository extends JpaRepository<RoleSkillRequirement, UUID> {

    /**
     * The requirements for a role, skill eagerly fetched.
     *
     * <p>Without the graph this is the classic N+1: the interview builder
     * iterates every requirement and reads its skill, producing one query per
     * skill on what should be a single read.
     */
    @EntityGraph(attributePaths = {"skill", "skill.category"})
    @Query("select r from RoleSkillRequirement r where r.jobRole.id = :jobRoleId order by r.importance, r.skill.name")
    List<RoleSkillRequirement> findByJobRole(@Param("jobRoleId") UUID jobRoleId);

    Optional<RoleSkillRequirement> findByJobRoleIdAndSkillId(UUID jobRoleId, UUID skillId);

    boolean existsByJobRoleIdAndSkillId(UUID jobRoleId, UUID skillId);

    boolean existsBySkillId(UUID skillId);

    void deleteByJobRoleIdAndSkillId(UUID jobRoleId, UUID skillId);
}
