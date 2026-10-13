package com.nextroundprep.document.controller;

import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.document.dto.ConfirmSkillsRequest;
import com.nextroundprep.document.dto.JobDescriptionRequest;
import com.nextroundprep.document.dto.JobDescriptionResponse;
import com.nextroundprep.document.dto.ResumeResponse;
import com.nextroundprep.document.service.JobDescriptionService;
import com.nextroundprep.document.service.ResumeService;
import com.nextroundprep.security.AppUserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Résumé and job-description upload (spec §7, §12 pages 7–8).
 *
 * <p>Both document types are <b>optional</b>: every endpoint here can go
 * unused and the interview wizard still works from the candidate's declared
 * role, skills and experience.
 */
@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

    private static final Set<String> JD_SORTS = Set.of("createdAt", "title", "company");

    private final ResumeService resumes;
    private final JobDescriptionService jobDescriptions;

    public DocumentController(ResumeService resumes, JobDescriptionService jobDescriptions) {
        this.resumes = resumes;
        this.jobDescriptions = jobDescriptions;
    }

    // --- résumés ----------------------------------------------------------

    @PostMapping("/resumes")
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeResponse uploadResume(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestPart("file") MultipartFile file) {
        return resumes.upload(file, principal);
    }

    @GetMapping("/resumes")
    public List<ResumeResponse> myResumes(@AuthenticationPrincipal AppUserPrincipal principal) {
        return resumes.list(principal);
    }

    @GetMapping("/resumes/{resumeId}")
    public ResumeResponse resume(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID resumeId) {
        return resumes.get(resumeId, principal);
    }

    @PutMapping("/resumes/{resumeId}/skills")
    public ResumeResponse confirmSkills(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID resumeId,
            @Valid @RequestBody ConfirmSkillsRequest request) {
        return resumes.confirmSkills(resumeId, request, principal);
    }

    @DeleteMapping("/resumes/{resumeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteResume(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID resumeId) {
        resumes.delete(resumeId, principal);
    }

    // --- job descriptions -------------------------------------------------

    @PostMapping("/job-descriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public JobDescriptionResponse createJobDescription(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody JobDescriptionRequest request) {
        return jobDescriptions.create(request, principal);
    }

    @PostMapping("/job-descriptions/upload")
    @ResponseStatus(HttpStatus.CREATED)
    public JobDescriptionResponse uploadJobDescription(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String title) {
        return jobDescriptions.upload(file, title, principal);
    }

    @GetMapping("/job-descriptions")
    public PageResponse<JobDescriptionResponse> listJobDescriptions(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {

        Pageable pageable =
                PageableFactory.of(page, size, sort, JD_SORTS, Sort.by("createdAt").descending());
        return jobDescriptions.list(principal, pageable);
    }

    @GetMapping("/job-descriptions/{id}")
    public JobDescriptionResponse jobDescription(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        return jobDescriptions.get(id, principal);
    }

    @PutMapping("/job-descriptions/{id}")
    public JobDescriptionResponse updateJobDescription(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody JobDescriptionRequest request) {
        return jobDescriptions.update(id, request, principal);
    }

    @DeleteMapping("/job-descriptions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteJobDescription(
            @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable UUID id) {
        jobDescriptions.delete(id, principal);
    }
}
