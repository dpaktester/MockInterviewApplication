package com.nextroundprep.assessment.repository;

import com.nextroundprep.assessment.entity.AssessmentQuestion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AssessmentQuestionRepository extends JpaRepository<AssessmentQuestion, UUID> {

    @EntityGraph(
            attributePaths = {
                "question",
                "question.primarySkill",
                "question.options",
                "section"
            })
    @Query("select aq from AssessmentQuestion aq where aq.session.id = :sessionId order by aq.displayOrder")
    List<AssessmentQuestion> findBySessionId(@Param("sessionId") UUID sessionId);

    @EntityGraph(attributePaths = {"question", "question.options", "session", "section"})
    @Query("select aq from AssessmentQuestion aq where aq.id = :id")
    Optional<AssessmentQuestion> findDetailById(@Param("id") UUID id);
}
