package com.nextroundprep.question.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Why one row of an import was rejected.
 *
 * <p>The offending row is kept verbatim so the administrator can fix the
 * source file without having to guess which line failed.
 */
@Entity
@Table(name = "question_import_errors")
public class QuestionImportError {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private QuestionImportBatch batch;

    @Column(name = "row_number", nullable = false)
    private int rowNumber;

    @Column(name = "error_code", nullable = false, length = 60)
    private String errorCode;

    @Column(name = "message", nullable = false, length = 2000)
    private String message;

    @Column(name = "field_name", length = 120)
    private String fieldName;

    @Column(name = "raw_row", columnDefinition = "TEXT")
    private String rawRow;

    protected QuestionImportError() {
        // for JPA
    }

    public QuestionImportError(
            QuestionImportBatch batch, int rowNumber, String errorCode, String message) {
        this.batch = batch;
        this.rowNumber = rowNumber;
        this.errorCode = errorCode;
        this.message = message;
    }

    public UUID getId() {
        return id;
    }

    public QuestionImportBatch getBatch() {
        return batch;
    }

    public int getRowNumber() {
        return rowNumber;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getMessage() {
        return message;
    }

    public String getFieldName() {
        return fieldName;
    }

    public void setFieldName(String fieldName) {
        this.fieldName = fieldName;
    }

    public String getRawRow() {
        return rawRow;
    }

    public void setRawRow(String rawRow) {
        this.rawRow = rawRow;
    }
}
