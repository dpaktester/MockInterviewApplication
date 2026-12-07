package com.nextroundprep.results.repository;

import com.nextroundprep.results.entity.QuestionBehavioralRubric;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionBehavioralRubricRepository
        extends JpaRepository<QuestionBehavioralRubric, UUID> {

    @Query(
            """
            select qbr from QuestionBehavioralRubric qbr
              join fetch qbr.rubric r
            where qbr.question.id = :questionId
              and r.active = true
            """)
    List<QuestionBehavioralRubric> findByQuestionId(@Param("questionId") UUID questionId);
}
