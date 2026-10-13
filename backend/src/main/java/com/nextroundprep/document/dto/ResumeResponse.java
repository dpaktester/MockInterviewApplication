package com.nextroundprep.document.dto;

import com.nextroundprep.document.entity.ParseStatus;
import com.nextroundprep.document.entity.Resume;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An uploaded résumé.
 *
 * <p>The extracted text is <b>not</b> returned by the list endpoint and is
 * only included on the detail view, because it is the largest field by an
 * order of magnitude and a list of twenty résumés would otherwise ship
 * several megabytes of text nobody is reading.
 */
public record ResumeResponse(
        UUID id,
        String originalFilename,
        String contentType,
        long sizeBytes,
        ParseStatus parseStatus,
        String parseError,
        Integer detectedExperienceMonths,
        Instant parsedAt,
        Instant uploadedAt,
        String extractedText,
        List<ParsedSkillResponse> skills) {

    /** Summary form: no extracted text, no skill proposals. */
    public static ResumeResponse summary(Resume resume) {
        return new ResumeResponse(
                resume.getId(),
                resume.getOriginalFilename(),
                resume.getContentType(),
                resume.getSizeBytes(),
                resume.getParseStatus(),
                resume.getParseError(),
                resume.getDetectedExperienceMonths(),
                resume.getParsedAt(),
                resume.getCreatedAt(),
                null,
                null);
    }

    public static ResumeResponse detail(Resume resume) {
        return new ResumeResponse(
                resume.getId(),
                resume.getOriginalFilename(),
                resume.getContentType(),
                resume.getSizeBytes(),
                resume.getParseStatus(),
                resume.getParseError(),
                resume.getDetectedExperienceMonths(),
                resume.getParsedAt(),
                resume.getCreatedAt(),
                resume.getExtractedText(),
                resume.getSkills().stream().map(ParsedSkillResponse::from).toList());
    }
}
