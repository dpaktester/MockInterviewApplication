package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.QuestionOption;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * An option as the candidate sees it.
 *
 * <p>A separate type from {@link QuestionOptionResponse} rather than the same
 * record with nulled fields: there is no field here that <em>could</em> hold
 * the answer key, so no mapping mistake can leak it.
 */
@Schema(description = "An answer option with the answer key removed")
public record CandidateOptionView(UUID id, String label, String text, int displayOrder) {

    public static CandidateOptionView from(QuestionOption entity) {
        return new CandidateOptionView(
                entity.getId(), entity.getLabel(), entity.getText(), entity.getDisplayOrder());
    }
}
