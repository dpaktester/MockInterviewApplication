package com.nextroundprep.results.repository;

import com.nextroundprep.results.entity.CandidateFeedback;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidateFeedbackRepository extends JpaRepository<CandidateFeedback, UUID> {

    List<CandidateFeedback> findBySessionIdOrderByCreatedAtDesc(UUID sessionId);
}
