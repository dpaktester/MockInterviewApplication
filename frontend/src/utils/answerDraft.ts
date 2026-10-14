import type { ServedQuestion } from '../types/api';

/** What the candidate has entered for one question, before it is saved. */
export interface AnswerDraft {
  answerText: string;
  booleanAnswer: boolean | null;
  selectedOptionIds: string[];
}

export function emptyDraft(): AnswerDraft {
  return { answerText: '', booleanAnswer: null, selectedOptionIds: [] };
}

/** Seeds a draft from whatever the server already has saved. */
export function draftFrom(question: ServedQuestion): AnswerDraft {
  const saved = question.savedAnswer;
  return {
    answerText: saved?.answerText ?? '',
    booleanAnswer: saved?.booleanAnswer ?? null,
    selectedOptionIds: saved?.selectedOptionIds ?? [],
  };
}

/** True when the candidate has entered anything at all. */
export function isAttempted(draft: AnswerDraft): boolean {
  return (
    draft.answerText.trim().length > 0 ||
    draft.booleanAnswer !== null ||
    draft.selectedOptionIds.length > 0
  );
}
