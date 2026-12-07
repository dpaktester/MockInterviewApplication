import { del, get, post, put } from './apiClient';
import type {
  ConfirmSkillsInput,
  JobDescription,
  JobDescriptionInput,
  Page,
  Resume,
} from '../types/api';

/**
 * Resume and job-description upload.
 *
 * Uploads go out as multipart. The content type is left unset deliberately:
 * the browser must add the multipart boundary itself, and naming the header
 * explicitly produces a boundary-less request the server rejects.
 */

export function uploadResume(file: File): Promise<Resume> {
  const form = new FormData();
  form.append('file', file);
  return post<Resume>('/documents/resumes', form);
}

export function listResumes(): Promise<Resume[]> {
  return get<Resume[]>('/documents/resumes');
}

export function getResume(resumeId: string): Promise<Resume> {
  return get<Resume>(`/documents/resumes/${resumeId}`);
}

/**
 * Confirm or reject the parser's skill proposals.
 *
 * Only confirmed skills reach the candidate profile; an unanswered proposal
 * stays pending rather than being treated as an implicit yes.
 */
export function confirmResumeSkills(
  resumeId: string,
  input: ConfirmSkillsInput,
): Promise<Resume> {
  return put<Resume>(`/documents/resumes/${resumeId}/skills`, input);
}

export function deleteResume(resumeId: string): Promise<void> {
  return del<void>(`/documents/resumes/${resumeId}`);
}

export function createJobDescription(
  input: JobDescriptionInput,
): Promise<JobDescription> {
  return post<JobDescription>('/documents/job-descriptions', input);
}

export function uploadJobDescription(
  file: File,
  title?: string,
): Promise<JobDescription> {
  const form = new FormData();
  form.append('file', file);
  return post<JobDescription>('/documents/job-descriptions/upload', form, {
    params: title ? { title } : undefined,
  });
}

export function listJobDescriptions(
  query: { page?: number; size?: number } = {},
): Promise<Page<JobDescription>> {
  return get<Page<JobDescription>>('/documents/job-descriptions', {
    params: query,
  });
}

export function getJobDescription(id: string): Promise<JobDescription> {
  return get<JobDescription>(`/documents/job-descriptions/${id}`);
}

export function updateJobDescription(
  id: string,
  input: JobDescriptionInput,
): Promise<JobDescription> {
  return put<JobDescription>(`/documents/job-descriptions/${id}`, input);
}

export function deleteJobDescription(id: string): Promise<void> {
  return del<void>(`/documents/job-descriptions/${id}`);
}
