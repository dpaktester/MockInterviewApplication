package com.nextroundprep.assessment.repository;

import com.nextroundprep.assessment.entity.AssessmentTemplate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AssessmentTemplateRepository extends JpaRepository<AssessmentTemplate, UUID> {

    @EntityGraph(attributePaths = {"sections", "jobRole"})
    @Query("select t from AssessmentTemplate t where t.id = :id")
    Optional<AssessmentTemplate> findDetailById(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"sections", "jobRole"})
    @Query("select t from AssessmentTemplate t where t.active = true order by t.name")
    List<AssessmentTemplate> findAllActive();
}
