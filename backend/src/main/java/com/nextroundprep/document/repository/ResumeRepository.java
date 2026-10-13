package com.nextroundprep.document.repository;

import com.nextroundprep.document.entity.Resume;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {

    Page<Resume> findByCandidateId(UUID candidateId, Pageable pageable);

    List<Resume> findByCandidateIdOrderByCreatedAtDesc(UUID candidateId);

    @EntityGraph(attributePaths = {"skills", "skills.skill", "candidate"})
    Optional<Resume> findDetailById(UUID id);

    Optional<Resume> findFirstByCandidateIdAndSha256(UUID candidateId, String sha256);
}
