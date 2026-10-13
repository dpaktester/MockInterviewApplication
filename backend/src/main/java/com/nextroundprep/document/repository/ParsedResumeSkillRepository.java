package com.nextroundprep.document.repository;

import com.nextroundprep.document.entity.ParsedResumeSkill;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParsedResumeSkillRepository extends JpaRepository<ParsedResumeSkill, UUID> {

    Optional<ParsedResumeSkill> findByIdAndResumeId(UUID id, UUID resumeId);
}
