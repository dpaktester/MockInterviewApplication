import { get, post } from './apiClient';
import type { Challenge, CodeRunInput, Page, Submission } from '../types/api';

/**
 * Coding challenges and the sandboxed runner.
 *
 * `run` executes against the public sample cases only and does not score;
 * `submit` executes against every case and records a scored attempt. Both
 * return the same shape, and in both the hidden cases are reduced to counts
 * by the server — the client never receives a hidden input or output.
 */

/** Looked up by *challenge* id, not question id. */
export function getChallenge(challengeId: string): Promise<Challenge> {
  return get<Challenge>(`/coding/challenges/${challengeId}`);
}

export function runCode(
  challengeId: string,
  input: CodeRunInput,
): Promise<Submission> {
  return post<Submission>(`/coding/challenges/${challengeId}/run`, input);
}

export function submitCode(
  challengeId: string,
  input: CodeRunInput,
): Promise<Submission> {
  return post<Submission>(`/coding/challenges/${challengeId}/submit`, input);
}

export function listSubmissions(
  challengeId: string,
  query: { page?: number; size?: number } = {},
): Promise<Page<Submission>> {
  return get<Page<Submission>>(`/coding/challenges/${challengeId}/submissions`, {
    params: query,
  });
}

export function getSubmission(submissionId: string): Promise<Submission> {
  return get<Submission>(`/coding/submissions/${submissionId}`);
}
