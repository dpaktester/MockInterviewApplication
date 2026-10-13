package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.QuestionImportError;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Why one import row was rejected")
public record ImportErrorResponse(
        int rowNumber, String errorCode, String message, String fieldName, String rawRow) {

    public static ImportErrorResponse from(QuestionImportError entity) {
        return new ImportErrorResponse(
                entity.getRowNumber(),
                entity.getErrorCode(),
                entity.getMessage(),
                entity.getFieldName(),
                entity.getRawRow());
    }
}
