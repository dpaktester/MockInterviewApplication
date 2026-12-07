package com.nextroundprep.results.repository;

import com.nextroundprep.results.entity.BehavioralRubric;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BehavioralRubricRepository extends JpaRepository<BehavioralRubric, UUID> {

    Optional<BehavioralRubric> findByCode(String code);

    boolean existsByCode(String code);

    List<BehavioralRubric> findByActiveTrueOrderByCompetencyAscNameAsc();
}
