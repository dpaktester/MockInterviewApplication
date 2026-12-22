import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import CodingWorkspace from '../components/CodingWorkspace';
import QuestionCard from '../components/QuestionCard';
import {
  draftFrom,
  isAttempted,
  type AnswerDraft,
} from '../utils/answerDraft';
import {
  getSession,
  listQuestions,
  saveAnswer,
  skipQuestion,
  startSession,
} from '../services/assessmentService';
import { errorMessage } from '../utils/errors';
import { CODING_QUESTION_TYPES, type ServedQuestion } from '../types/api';

const AUTOSAVE_DELAY_MS = 1500;

function formatClock(totalSeconds: number): string {
  const safe = Math.max(0, Math.floor(totalSeconds));
  const hours = Math.floor(safe / 3600);
  const minutes = Math.floor((safe % 3600) / 60);
  const seconds = safe % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  return hours > 0
    ? `${hours}:${pad(minutes)}:${pad(seconds)}`
    : `${pad(minutes)}:${pad(seconds)}`;
}

/**
 * The interview runner.
 *
 * Questions are fetched once and navigated locally rather than re-fetched per
 * step: the served set is snapshotted at creation time and cannot change
 * mid-interview, so a round trip per question would only add latency to the
 * one screen where latency is most visible.
 */
export default function InterviewRunnerPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const session = useQuery({
    queryKey: ['assessments', id],
    queryFn: () => getSession(id),
    enabled: Boolean(id),
  });

  const started =
    session.data?.status === 'IN_PROGRESS' ||
    session.data?.status === 'SUBMITTED';

  const questions = useQuery({
    queryKey: ['assessments', id, 'questions'],
    queryFn: () => listQuestions(id),
    enabled: Boolean(id) && started,
    staleTime: Infinity,
  });

  const start = useMutation({
    mutationFn: () => startSession(id),
    onSuccess: (data) => queryClient.setQueryData(['assessments', id], data),
  });

  const [index, setIndex] = useState(0);
  const [drafts, setDrafts] = useState<Record<string, AnswerDraft>>({});
  const [flags, setFlags] = useState<Record<string, boolean>>({});
  const [statuses, setStatuses] = useState<Record<string, string>>({});
  const [saveState, setSaveState] = useState<'idle' | 'saving' | 'saved' | 'error'>(
    'idle',
  );
  const [saveError, setSaveError] = useState<string | null>(null);
  const [secondsLeft, setSecondsLeft] = useState<number | null>(null);

  // Keep a client-side elapsed-time accumulator for each question. The server
  // stores the last value it receives, so autosaves must send the current
  // question's elapsed time instead of null.
  const timeSpentRef = useRef<Record<string, number>>({});
  const activeQuestionTimerRef = useRef({ questionId: '', startedAtMs: Date.now() });

  const list: ServedQuestion[] = useMemo(() => questions.data ?? [], [questions.data]);
  const current = list[index];

  // Seed the local drafts from whatever was autosaved previously, so a
  // reload or a resumed session comes back with the candidate's work.
  useEffect(() => {
    if (!list.length) return;
    setDrafts((existing) => {
      if (Object.keys(existing).length) return existing;
      const seeded: Record<string, AnswerDraft> = {};
      const seededStatus: Record<string, string> = {};
      const seededFlags: Record<string, boolean> = {};
      for (const question of list) {
        seeded[question.assessmentQuestionId] = draftFrom(question);
        seededStatus[question.assessmentQuestionId] = question.status;
        seededFlags[question.assessmentQuestionId] = question.status === 'FLAGGED';
      }
      setStatuses(seededStatus);
      setFlags(seededFlags);
      return seeded;
    });
  }, [list]);

  useEffect(() => {
    if (!current) return;
    const questionId = current.assessmentQuestionId;
    if (timeSpentRef.current[questionId] == null) {
      timeSpentRef.current[questionId] = current.savedAnswer?.timeSpentSeconds ?? 0;
    }
    activeQuestionTimerRef.current = {
      questionId,
      startedAtMs: Date.now(),
    };
  }, [current?.assessmentQuestionId]);

  const elapsedFor = useCallback((questionId: string) => {
    const stored = timeSpentRef.current[questionId] ?? 0;
    const active = activeQuestionTimerRef.current;
    if (active.questionId !== questionId) return stored;
    return stored + Math.floor((Date.now() - active.startedAtMs) / 1000);
  }, []);

  // The countdown is seeded from the server's `secondsRemaining` rather than
  // computed from the local clock, so a paused tab or a skewed machine clock
  // cannot hand the candidate extra time.
  const serverRemaining = session.data?.secondsRemaining;
  useEffect(() => {
    if (serverRemaining == null) return;
    setSecondsLeft(serverRemaining);
  }, [serverRemaining]);

  const ticking =
    secondsLeft !== null && session.data?.status === 'IN_PROGRESS';
  useEffect(() => {
    if (!ticking) return undefined;
    const timer = window.setInterval(() => {
      setSecondsLeft((value) =>
        value == null ? value : Math.max(0, value - 1),
      );
    }, 1000);
    return () => window.clearInterval(timer);
  }, [ticking]);

  const persist = useCallback(
    async (questionId: string, draft: AnswerDraft, flagged: boolean) => {
      setSaveState('saving');
      try {
        const timeSpentSeconds = elapsedFor(questionId);
        const updated = await saveAnswer(id, questionId, {
          answerText: draft.answerText || null,
          booleanAnswer: draft.booleanAnswer,
          selectedOptionIds: draft.selectedOptionIds,
          timeSpentSeconds,
          flagged,
        });
        timeSpentRef.current[questionId] = timeSpentSeconds;
        if (activeQuestionTimerRef.current.questionId === questionId) {
          activeQuestionTimerRef.current.startedAtMs = Date.now();
        }
        setStatuses((s) => ({ ...s, [questionId]: updated.status }));
        setSaveState('saved');
        setSaveError(null);
      } catch (error) {
        setSaveState('error');
        setSaveError(errorMessage(error));
      }
    },
    [elapsedFor, id],
  );

  // One pending autosave at a time, keyed by nothing: the timer is reset on
  // every keystroke so only the final value of a burst is sent.
  const timerRef = useRef<number | null>(null);
  const scheduleSave = useCallback(
    (questionId: string, draft: AnswerDraft, flagged: boolean) => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
      timerRef.current = window.setTimeout(() => {
        void persist(questionId, draft, flagged);
      }, AUTOSAVE_DELAY_MS);
    },
    [persist],
  );

  useEffect(
    () => () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
    },
    [],
  );

  const skip = useMutation({
    mutationFn: () => skipQuestion(id, current!.assessmentQuestionId),
    onSuccess: (updated) => {
      setStatuses((s) => ({ ...s, [updated.assessmentQuestionId]: updated.status }));
      setIndex((i) => Math.min(i + 1, list.length - 1));
    },
    onError: (error) => setSaveError(errorMessage(error)),
  });

  if (!id) return <Alert tone="error">No interview was specified.</Alert>;
  if (session.isLoading) return <Spinner label="Loading your interview" />;
  if (session.isError) return <Alert tone="error">{errorMessage(session.error)}</Alert>;

  const data = session.data!;

  if (data.status === 'CREATED') {
    return (
      <section className="nrp-page nrp-stack">
        <h1>{data.title}</h1>
        <p>
          {data.totalQuestions} questions, {data.requestedDurationMinutes} minutes.
          The clock starts when you begin and does not pause.
        </p>
        {data.warnings.length > 0 ? (
          <Alert tone="warning" title="Before you start">
            <ul>
              {data.warnings.map((warning) => (
                <li key={warning}>{warning}</li>
              ))}
            </ul>
          </Alert>
        ) : null}
        {start.isError ? <Alert tone="error">{errorMessage(start.error)}</Alert> : null}
        <button type="button" className="nrp-button" onClick={() => start.mutate()} disabled={start.isPending}>
          {start.isPending ? 'Starting…' : 'Start the interview'}
        </button>
      </section>
    );
  }

  if (data.status !== 'IN_PROGRESS') {
    return (
      <section className="nrp-page nrp-stack">
        <h1>{data.title}</h1>
        <Alert tone="info">
          This interview is {data.status.toLowerCase().replace('_', ' ')}. It can no
          longer be edited.
        </Alert>
        <Link to={`/results/${data.id}`}>View the result</Link>
      </section>
    );
  }

  if (questions.isLoading) return <Spinner label="Loading questions" />;
  if (questions.isError) {
    return <Alert tone="error">{errorMessage(questions.error)}</Alert>;
  }
  if (!current) {
    return <Alert tone="warning">This interview has no questions.</Alert>;
  }

  const draft = drafts[current.assessmentQuestionId] ?? draftFrom(current);
  const flagged = Boolean(flags[current.assessmentQuestionId]);
  const isCoding = CODING_QUESTION_TYPES.includes(current.questionType);

  const moveTo = async (nextIndex: number) => {
    await persist(current.assessmentQuestionId, draft, flagged);
    setIndex(nextIndex);
  };

  const skipCurrent = async () => {
    await persist(current.assessmentQuestionId, draft, flagged);
    skip.mutate();
  };

  const review = async () => {
    await persist(current.assessmentQuestionId, draft, flagged);
    navigate(`/interviews/${id}/review`);
  };

  const update = (next: AnswerDraft) => {
    setDrafts((all) => ({ ...all, [current.assessmentQuestionId]: next }));
    scheduleSave(current.assessmentQuestionId, next, flagged);
  };

  const toggleFlag = () => {
    const next = !flagged;
    setFlags((all) => ({ ...all, [current.assessmentQuestionId]: next }));
    void persist(current.assessmentQuestionId, draft, next);
  };

  return (
    <section className="nrp-runner">
      <header className="nrp-runner__header">
        <div>
          <h1>{data.title}</h1>
          <p className="nrp-text-muted">
            Question {index + 1} of {list.length} · {current.sectionType} ·{' '}
            {current.difficulty}
          </p>
        </div>
        <div className="nrp-runner__clock">
          <span
            className={
              secondsLeft != null && secondsLeft < 300
                ? 'nrp-clock nrp-clock--urgent'
                : 'nrp-clock'
            }
            role="timer"
            aria-live="off"
          >
            {secondsLeft == null ? '—' : formatClock(secondsLeft)}
          </span>
          <span className="nrp-text-muted nrp-text-small" role="status">
            {saveState === 'saving'
              ? 'Saving…'
              : saveState === 'saved'
                ? 'All changes saved'
                : saveState === 'error'
                  ? 'Not saved'
                  : ''}
          </span>
        </div>
      </header>

      {saveError ? <Alert tone="error">{saveError}</Alert> : null}

      <nav className="nrp-palette" aria-label="Question navigation">
        {list.map((question, position) => {
          const status = statuses[question.assessmentQuestionId] ?? question.status;
          return (
            <button
              key={question.assessmentQuestionId}
              type="button"
              className={`nrp-palette__item nrp-palette__item--${status.toLowerCase()}${
                position === index ? ' nrp-palette__item--current' : ''
              }`}
              aria-current={position === index ? 'true' : undefined}
              onClick={() => void moveTo(position)}
            >
              {position + 1}
            </button>
          );
        })}
      </nav>

      <article className="nrp-question">
        <p className="nrp-text-muted nrp-text-small">
          {current.publicRef}
          {current.skillName ? ` · ${current.skillName}` : ''} ·{' '}
          {Number(current.maxScore)} point{Number(current.maxScore) === 1 ? '' : 's'}
        </p>
        <h2>{current.questionText}</h2>

        {isCoding && current.codingChallengeId ? (
          <CodingWorkspace
            key={current.assessmentQuestionId}
            challengeId={current.codingChallengeId}
            assessmentQuestionId={current.assessmentQuestionId}
            initialSource={draft.answerText}
            onSourceChange={(source) => update({ ...draft, answerText: source })}
          />
        ) : (
          <>
            {isCoding ? (
              <Alert tone="warning">
                This coding question has no challenge attached, so the editor cannot
                be opened. Describe your approach below instead.
              </Alert>
            ) : null}
            <QuestionCard question={current} draft={draft} onChange={update} />
          </>
        )}
      </article>

      <footer className="nrp-runner__footer">
        <button
          type="button"
          className="nrp-button nrp-button--secondary"
          disabled={index === 0}
          onClick={() => void moveTo(Math.max(0, index - 1))}
        >
          Previous
        </button>
        <button
          type="button"
          className="nrp-button nrp-button--secondary"
          onClick={toggleFlag}
          aria-pressed={flagged}
        >
          {flagged ? 'Unflag' : 'Flag for review'}
        </button>
        <button
          type="button"
          className="nrp-button nrp-button--secondary"
          disabled={skip.isPending || isAttempted(draft)}
          onClick={() => void skipCurrent()}
          title={
            isAttempted(draft)
              ? 'Clear your answer before skipping this question'
              : undefined
          }
        >
          Skip
        </button>
        <button
          type="button"
          className="nrp-button nrp-button--secondary"
          disabled={index >= list.length - 1}
          onClick={() => void moveTo(Math.min(list.length - 1, index + 1))}
        >
          Next
        </button>
        <button type="button" className="nrp-button" onClick={() => void review()}>
          Review &amp; submit
        </button>
      </footer>
    </section>
  );
}
