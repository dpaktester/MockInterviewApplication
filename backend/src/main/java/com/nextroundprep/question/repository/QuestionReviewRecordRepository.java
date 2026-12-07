package com.nextroundprep.question.repository;

import com.nextroundprep.question.entity.QuestionReviewRecord;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface QuestionReviewRecordRepository extends JpaRepository<QuestionReviewRecord, UUID> {

    @EntityGraph(attributePaths = {"reviewer"})
    List<QuestionReviewRecord> findByQuestionIdOrderByCreatedAtAsc(UUID questionId);
}
