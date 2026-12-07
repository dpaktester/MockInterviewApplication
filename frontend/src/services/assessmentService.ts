import { apiClient, get, post, put } from './apiClient';
import type {
  AnswerState,
  InterviewConfigInput,
  Page,
  SaveAnswerInput,
  ServedQuestion,
  Session,
  SessionStatus,
} from '../types/api';

/** Assessment sessions: creation, the runner loop, and submission. */

export function createSession(config: InterviewConfigInput): Promise<Session> {
  return post<Session>('/assessments', config);
}

export function listSessions(query: {
  status?: SessionStatus;
  page?: number;
  size?: number;
  sort?: string[];
} = {}): Promise<Page<Session>> {
  return get<Page<Session>>('/assessments', { params: query });
}

export function getSession(id: string): Promise<Session> {
  return get<Session>(`/assessments/${id}`);
}

export function startSession(id: string): Promise<Session> {
  return post<Session>(`/assessments/${id}/start`);
}

export function listQuestions(id: string): Promise<ServedQuestion[]> {
  return get<ServedQuestion[]>(`/assessments/${id}/questions`);
}

/**
 * The next unanswered question, or `null` when there are none left.
 *
 * The endpoint answers `204 No Content` in that case, which axios surfaces as
 * a success with an empty body rather than an error, so it is translated to
 * `null` here instead of leaving every caller to test `status === 204`.
 */
export async function nextQuestion(id: string): Promise<ServedQuestion | null> {
  const response = await apiClient.get<ServedQuestion | ''>(
    `/assessments/${id}/questions/next`,
  );
  return response.status === 204 || !response.data ? null : response.data;
}

export function getQuestion(
  id: string,
  questionId: string,
): Promise<ServedQuestion> {
  return get<ServedQuestion>(`/assessments/${id}/questions/${questionId}`);
}

/** Autosave. The endpoint is an idempotent upsert, so retries are safe. */
export function saveAnswer(
  id: string,
  questionId: string,
  input: SaveAnswerInput,
): Promise<ServedQuestion> {
  return put<ServedQuestion>(
    `/assessments/${id}/questions/${questionId}/answer`,
    input,
  );
}

export function skipQuestion(
  id: string,
  questionId: string,
): Promise<ServedQuestion> {
  return post<ServedQuestion>(`/assessments/${id}/questions/${questionId}/skip`);
}

export function reviewSession(id: string): Promise<AnswerState[]> {
  return get<AnswerState[]>(`/assessments/${id}/review`);
}

export function submitSession(id: string): Promise<Session> {
  return post<Session>(`/assessments/${id}/submit`);
}

export function abandonSession(id: string): Promise<Session> {
  return post<Session>(`/assessments/${id}/abandon`);
}
