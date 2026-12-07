package com.nextroundprep.question.dto;

import com.nextroundprep.question.entity.ImportFormat;
import com.nextroundprep.question.entity.ImportStatus;
import com.nextroundprep.question.entity.QuestionImportBatch;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The outcome of a bulk import.
 *
 * <p>Returned for both a dry run and a real run; {@code dryRun} is the only
 * thing that distinguishes "this is what would happen" from "this is what
 * happened".
 */
@Schema(description = "Per-batch import report")
public record ImportReportResponse(
        UUID batchId,
        String filename,
        ImportFormat format,
        ImportStatus status,
        boolean dryRun,
        int totalRows,
        int importedCount,
        int duplicateCount,
        int failedCount,
        Instant createdAt,
        Instant completedAt,
        List<ImportErrorResponse> errors) {

    public static ImportReportResponse from(QuestionImportBatch batch) {
        return new ImportReportResponse(
                batch.getId(),
                batch.getFilename(),
                batch.getFormat(),
                batch.getStatus(),
                batch.isDryRun(),
                batch.getTotalRows(),
                batch.getImportedCount(),
                batch.getDuplicateCount(),
                batch.getFailedCount(),
                batch.getCreatedAt(),
                batch.getCompletedAt(),
                batch.getErrors().stream()
                        .sorted((a, b) -> Integer.compare(a.getRowNumber(), b.getRowNumber()))
                        .map(ImportErrorResponse::from)
                        .toList());
    }
}
