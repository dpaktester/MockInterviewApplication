package com.nextroundprep.question.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "One selectable answer. 'correct' is answer key and is never echoed to candidates.")
public record QuestionOptionRequest(
        @NotBlank @Size(max = 10) String label,
        @NotBlank @Size(max = 4000) String text,
        boolean correct,
        @Size(max = 2000) String explanation,
        Integer displayOrder) {}
