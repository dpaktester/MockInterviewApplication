import { get, patch, post, put } from './apiClient';
import type {
  AuditEvent,
  CoverageReport,
  CreateUserInput,
  Difficulty,
  ImportReport,
  ManagedUser,
  Page,
  PlatformStats,
  Question,
  QuestionInput,
  ReviewStatus,
  RoleCode,
  Setting,
  UpdateUserInput,
  UserStatus,
} from '../types/api';

/** The administrator surface: stats, users, question review, audit, settings. */

export function getStats(): Promise<PlatformStats> {
  return get<PlatformStats>('/admin/stats');
}

export interface AuditQuery {
  eventType?: string;
  resourceType?: string;
  actorUserId?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
  sort?: string[];
}

export function listAuditEvents(
  query: AuditQuery = {},
): Promise<Page<AuditEvent>> {
  return get<Page<AuditEvent>>('/admin/audit-events', { params: query });
}

export function listAuditEventTypes(): Promise<string[]> {
  return get<string[]>('/admin/audit-events/types');
}

export function listSettings(category?: string): Promise<Setting[]> {
  return get<Setting[]>('/admin/settings', {
    params: category ? { category } : undefined,
  });
}

export function updateSetting(key: string, value: string): Promise<Setting> {
  return put<Setting>(`/admin/settings/${encodeURIComponent(key)}`, { value });
}

export interface UserQuery {
  search?: string;
  status?: UserStatus;
  role?: RoleCode;
  page?: number;
  size?: number;
  sort?: string[];
}

export function listUsers(query: UserQuery = {}): Promise<Page<ManagedUser>> {
  return get<Page<ManagedUser>>('/users', { params: query });
}

export function createUser(input: CreateUserInput): Promise<ManagedUser> {
  return post<ManagedUser>('/users', input);
}

export function updateUser(
  id: string,
  input: UpdateUserInput,
): Promise<ManagedUser> {
  return patch<ManagedUser>(`/users/${id}`, input);
}

export function disableUser(id: string): Promise<ManagedUser> {
  return post<ManagedUser>(`/users/${id}/disable`);
}

export interface QuestionQuery {
  search?: string;
  skillId?: string;
  jobFamilyId?: string;
  difficulty?: Difficulty;
  reviewStatus?: ReviewStatus;
  authorId?: string;
  activeOnly?: boolean;
  page?: number;
  size?: number;
  sort?: string[];
}

export function searchQuestions(
  query: QuestionQuery = {},
): Promise<Page<Question>> {
  return get<Page<Question>>('/admin/questions', { params: query });
}

export function listPendingQuestions(
  page = 0,
  size = 20,
): Promise<Page<Question>> {
  return get<Page<Question>>('/admin/questions/pending', {
    params: { page, size },
  });
}

export function approveQuestion(
  id: string,
  comments?: string,
): Promise<Question> {
  return post<Question>(`/admin/questions/${id}/approve`, { comments });
}

export function rejectQuestion(
  id: string,
  comments: string,
): Promise<Question> {
  return post<Question>(`/admin/questions/${id}/reject`, { comments });
}

export function archiveQuestion(
  id: string,
  comments?: string,
): Promise<Question> {
  return post<Question>(`/admin/questions/${id}/archive`, { comments });
}

export function createQuestionAsAdmin(input: QuestionInput): Promise<Question> {
  return post<Question>('/admin/questions', input);
}

export function getCoverage(): Promise<CoverageReport> {
  return get<CoverageReport>('/admin/questions/counts');
}

export function listImportBatches(): Promise<ImportReport[]> {
  return get<ImportReport[]>('/admin/questions/import');
}

/**
 * Uploads a CSV or JSON file of questions.
 *
 * `dryRun` validates every row and reports the errors without writing
 * anything, which is the only safe way to find out what a large file will do.
 */
export function importQuestions(
  file: File,
  dryRun: boolean,
): Promise<ImportReport> {
  const form = new FormData();
  form.append('file', file);
  return post<ImportReport>('/admin/questions/import', form, {
    params: { dryRun },
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}
