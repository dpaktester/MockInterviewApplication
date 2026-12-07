import { del, get, put } from './apiClient';
import type {
  CandidateFeedback,
  CandidateFeedbackInput,
  InterviewFeedback,
  InterviewFeedbackInput,
  Page,
  RecruiterAnswer,
  RecruiterSession,
  Rubric,
  RubricScore,
  RubricScoreInput,
  SessionStatus,
} from '../types/api';

/** The recruiter review queue, rubric scoring, and both kinds of feedback. */

export interface QueueQuery {
  candidateId?: string;
  status?: SessionStatus;
  page?: number;
  size?: number;
  sort?: string[];
}

export function listQueue(
  query: QueueQuery = {},
): Promise<Page<RecruiterSession>> {
  return get<Page<RecruiterSession>>('/recruiter/sessions', {
    params: query,
  });
}

export function listAnswers(sessionId: string): Promise<RecruiterAnswer[]> {
  return get<RecruiterAnswer[]>(`/recruiter/sessions/${sessionId}/answers`);
}

export function listRubrics(): Promise<Rubric[]> {
  return get<Rubric[]>('/rubrics');
}

export function listRubricScores(answerId: string): Promise<RubricScore[]> {
  return get<RubricScore[]>(`/answers/${answerId}/rubric-scores`);
}

/** Upserts one rubric's score against an answer. */
export function saveRubricScore(
  answerId: string,
  input: RubricScoreInput,
): Promise<RubricScore> {
  return put<RubricScore>(`/answers/${answerId}/rubric-scores`, input);
}

export function getInterviewFeedback(
  sessionId: string,
): Promise<InterviewFeedback[]> {
  return get<InterviewFeedback[]>(`/feedback/sessions/${sessionId}/interview`);
}

export function saveInterviewFeedback(
  sessionId: string,
  input: InterviewFeedbackInput,
): Promise<InterviewFeedback> {
  return put<InterviewFeedback>(
    `/feedback/sessions/${sessionId}/interview`,
    input,
  );
}

export function getCandidateFeedback(
  sessionId: string,
): Promise<CandidateFeedback[]> {
  return get<CandidateFeedback[]>(`/feedback/sessions/${sessionId}/candidate`);
}

export function saveCandidateFeedback(
  sessionId: string,
  input: CandidateFeedbackInput,
): Promise<CandidateFeedback> {
  return put<CandidateFeedback>(
    `/feedback/sessions/${sessionId}/candidate`,
    input,
  );
}

export function deleteCandidateFeedback(feedbackId: string): Promise<void> {
  return del<void>(`/feedback/candidate/${feedbackId}`);
}
