package com.nextroundprep.question.repository;

import com.nextroundprep.question.entity.QuestionImportBatch;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface QuestionImportBatchRepository extends JpaRepository<QuestionImportBatch, UUID> {

    @EntityGraph(attributePaths = {"errors", "uploadedBy"})
    Optional<QuestionImportBatch> findWithErrorsById(UUID id);

    Page<QuestionImportBatch> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
