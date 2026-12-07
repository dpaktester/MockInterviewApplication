package com.nextroundprep.coding.repository;

import com.nextroundprep.coding.entity.ReferenceSolution;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Administrator-only access to model solutions.
 *
 * <p>There is deliberately no candidate-facing caller of this repository, and
 * no DTO in {@code coding.dto} carries a source-code field.
 */
public interface ReferenceSolutionRepository extends JpaRepository<ReferenceSolution, UUID> {

    List<ReferenceSolution> findByChallengeId(UUID challengeId);
}
