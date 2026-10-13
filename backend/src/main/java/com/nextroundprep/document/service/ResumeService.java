package com.nextroundprep.document.service;

import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.UnsupportedFormatException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.document.dto.ConfirmSkillsRequest;
import com.nextroundprep.document.dto.ResumeResponse;
import com.nextroundprep.document.entity.ParseStatus;
import com.nextroundprep.document.entity.ParsedResumeSkill;
import com.nextroundprep.document.entity.Resume;
import com.nextroundprep.document.repository.ResumeRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Résumé upload, parsing and the candidate's confirmation of what was found.
 *
 * <p><b>Parsing never fails the upload.</b> Résumés are optional by
 * specification (§7) and the interview falls back to the candidate's declared
 * role, skills and experience, so an unreadable file is stored with a
 * {@code FAILED} status and an explanation rather than rejected with a 4xx.
 * The one exception is a file that is not a document at all, which is refused
 * at the storage boundary before anything is written — accepting it would
 * mean keeping arbitrary bytes on disk for no benefit.
 *
 * <p>A résumé belongs to exactly one candidate and is never visible to
 * anyone else, administrators included: it is a personal document uploaded
 * for one purpose, and no feature of the platform needs a third party to read
 * it.
 */
@Service
public class ResumeService {

    private final ResumeRepository resumes;
    private final UserRepository users;
    private final DocumentStorageService storage;
    private final TextExtractor extractor;
    private final SkillExtractor skillExtractor;
    private final ExperienceDetector experienceDetector;

    public ResumeService(
            ResumeRepository resumes,
            UserRepository users,
            DocumentStorageService storage,
            TextExtractor extractor,
            SkillExtractor skillExtractor,
            ExperienceDetector experienceDetector) {
        this.resumes = resumes;
        this.users = users;
        this.storage = storage;
        this.extractor = extractor;
        this.skillExtractor = skillExtractor;
        this.experienceDetector = experienceDetector;
    }

    @Transactional
    public ResumeResponse upload(MultipartFile file, AppUserPrincipal principal) {
        DocumentStorageService.StoredFile stored = storage.store(file, "resumes");
        User candidate = users.getReferenceById(principal.id());

        Resume resume =
                new Resume(
                        candidate,
                        stored.originalFilename(),
                        file.getContentType(),
                        stored.size(),
                        stored.storagePath(),
                        stored.sha256());

        try {
            String text = extractor.extract(stored.content(), file.getContentType());
            if (text.isBlank()) {
                // A scanned résumé is a real case: the file is a valid PDF
                // with no text layer. Saying so is more useful than an empty
                // skill list the candidate cannot explain.
                resume.failParse(
                        ParseStatus.UNSUPPORTED,
                        "No text could be read. If this is a scan, upload a text-based PDF or DOCX.");
            } else {
                resume.completeParse(text, experienceDetector.detect(text));
                skillExtractor
                        .extract(text)
                        .forEach(
                                match -> {
                                    ParsedResumeSkill proposal =
                                            new ParsedResumeSkill(
                                                    match.skill(), match.rawLabel(), match.confidence());
                                    proposal.setEvidenceSnippet(match.evidence());
                                    resume.addSkill(proposal);
                                });
            }
        } catch (UnsupportedFormatException e) {
            resume.failParse(ParseStatus.FAILED, e.getMessage());
        }

        return ResumeResponse.detail(resumes.save(resume));
    }

    @Transactional(readOnly = true)
    public List<ResumeResponse> list(AppUserPrincipal principal) {
        return resumes.findByCandidateIdOrderByCreatedAtDesc(principal.id()).stream()
                .map(ResumeResponse::summary)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeResponse get(UUID resumeId, AppUserPrincipal principal) {
        return ResumeResponse.detail(requireOwned(resumeId, principal));
    }

    /**
     * Applies the candidate's decisions on the proposed skills.
     *
     * <p>Ids that do not belong to this résumé are rejected outright rather
     * than skipped: silently ignoring them would let a typo look like a
     * successful save.
     */
    @Transactional
    public ResumeResponse confirmSkills(
            UUID resumeId, ConfirmSkillsRequest request, AppUserPrincipal principal) {

        Resume resume = requireOwned(resumeId, principal);
        List<UUID> confirmed = request.confirmedOrEmpty();
        List<UUID> rejected = request.rejectedOrEmpty();
        if (confirmed.isEmpty() && rejected.isEmpty()) {
            throw new ValidationException("Confirm or reject at least one proposed skill");
        }
        if (confirmed.stream().anyMatch(rejected::contains)) {
            throw new ValidationException("A skill cannot be both confirmed and rejected");
        }

        for (UUID id : confirmed) {
            proposal(resume, id).decide(true);
        }
        for (UUID id : rejected) {
            proposal(resume, id).decide(false);
        }
        return ResumeResponse.detail(resumes.save(resume));
    }

    @Transactional
    public void delete(UUID resumeId, AppUserPrincipal principal) {
        Resume resume = requireOwned(resumeId, principal);
        String path = resume.getStoragePath();
        resumes.delete(resume);
        // Deleted after the row, so a failure to remove the file leaves an
        // orphan on disk rather than a row pointing at nothing.
        storage.delete(path);
    }

    /** The skills the candidate confirmed, for pre-filling the wizard. */
    @Transactional(readOnly = true)
    public List<UUID> confirmedSkillIds(UUID resumeId, UUID candidateId) {
        return resumes
                .findDetailById(resumeId)
                .filter(resume -> resume.isOwnedBy(candidateId))
                .map(
                        resume ->
                                resume.getSkills().stream()
                                        .filter(ParsedResumeSkill::isConfirmed)
                                        .filter(skill -> skill.getSkill() != null)
                                        .map(skill -> skill.getSkill().getId())
                                        .toList())
                .orElse(List.of());
    }

    private ParsedResumeSkill proposal(Resume resume, UUID proposalId) {
        return resume.getSkills().stream()
                .filter(skill -> proposalId.equals(skill.getId()))
                .findFirst()
                .orElseThrow(() -> NotFoundException.of("Proposed skill"));
    }

    /**
     * Loads a résumé the caller owns.
     *
     * <p>Refusals are {@code 404} rather than {@code 403} so the endpoint does
     * not confirm that a given id belongs to somebody.
     */
    private Resume requireOwned(UUID resumeId, AppUserPrincipal principal) {
        Resume resume =
                resumes.findDetailById(resumeId).orElseThrow(() -> NotFoundException.of("Resume"));
        if (!resume.isOwnedBy(principal.id())) {
            throw NotFoundException.of("Resume");
        }
        return resume;
    }
}
