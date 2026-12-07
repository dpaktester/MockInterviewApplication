package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.QuestionOption;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** An option with its answer key. Author and administrator views only. */
@Schema(description = "An answer option including correctness — never returned to candidates")
public record QuestionOptionResponse(
        UUID id, String label, String text, boolean correct, String explanation, int displayOrder) {

    public static QuestionOptionResponse from(QuestionOption entity) {
        return new QuestionOptionResponse(
                entity.getId(),
                entity.getLabel(),
                entity.getText(),
                entity.isCorrect(),
                entity.getExplanation(),
                entity.getDisplayOrder());
    }
}
