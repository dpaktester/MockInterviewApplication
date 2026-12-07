package com.nextroundprep.results.repository;

import com.nextroundprep.results.entity.InterviewFeedback;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewFeedbackRepository extends JpaRepository<InterviewFeedback, UUID> {

    Optional<InterviewFeedback> findBySessionIdAndRecruiterId(UUID sessionId, UUID recruiterId);

    List<InterviewFeedback> findBySessionId(UUID sessionId);
}
