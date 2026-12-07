package com.nextroundprep.assessment.repository;

import com.nextroundprep.assessment.entity.CandidateAnswer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CandidateAnswerRepository extends JpaRepository<CandidateAnswer, UUID> {

    Optional<CandidateAnswer> findByAssessmentQuestionId(UUID assessmentQuestionId);

    @EntityGraph(attributePaths = {"assessmentQuestion", "assessmentQuestion.question"})
    @Query("select a from CandidateAnswer a where a.session.id = :sessionId")
    List<CandidateAnswer> findBySessionId(@Param("sessionId") UUID sessionId);
}
