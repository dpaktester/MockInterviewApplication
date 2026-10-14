import { get, post, put } from './apiClient';
import type { Page, Question, QuestionInput, ReviewRecord } from '../types/api';

/**
 * Question authoring.
 *
 * This is the candidate- and administrator-facing side of the question bank.
 * The specification forbids an interviewer from authoring the questions they
 * will later grade, so the server rejects a recruiter here; nothing in this
 * module is reachable from a recruiter screen.
 */

export function createQuestion(input: QuestionInput): Promise<Question> {
  return post<Question>('/questions', input);
}

export function updateQuestion(
  id: string,
  input: QuestionInput,
): Promise<Question> {
  return put<Question>(`/questions/${id}`, input);
}

/** Move a draft into the approval queue. Drafts are never served. */
export function submitForReview(id: string): Promise<Question> {
  return post<Question>(`/questions/${id}/submit`);
}

export function getQuestion(id: string): Promise<Question> {
  return get<Question>(`/questions/${id}`);
}

export function getQuestionHistory(id: string): Promise<ReviewRecord[]> {
  return get<ReviewRecord[]>(`/questions/${id}/history`);
}

export function listMyQuestions(
  query: { page?: number; size?: number } = {},
): Promise<Page<Question>> {
  return get<Page<Question>>('/questions/mine', { params: query });
}
