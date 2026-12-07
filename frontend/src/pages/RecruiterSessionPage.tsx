import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import RubricScorer from '../components/RubricScorer';
import InterviewFeedbackForm from '../components/InterviewFeedbackForm';
import { listAnswers, listRubrics } from '../services/recruiterService';
import { recomputeResult } from '../services/resultService';
import { errorMessage } from '../utils/errors';
import type { RecruiterAnswer } from '../types/api';

function verdict(answer: RecruiterAnswer): string {
  if (answer.correct == null) return 'Not auto-scored';
  return answer.correct ? 'Correct' : 'Incorrect';
}

/**
 * One candidate's session as a reviewer sees it: every answer alongside the
 * model answer, rubric scoring for the free-text ones, and the confidential
 * write-up.
 */
export default function RecruiterSessionPage() {
  const { id = '' } = useParams();
  const queryClient = useQueryClient();
  const [recomputed, setRecomputed] = useState(false);

  const answers = useQuery({
    queryKey: ['recruiter', 'answers', id],
    queryFn: () => listAnswers(id),
    enabled: Boolean(id),
  });

  const rubrics = useQuery({
    queryKey: ['rubrics'],
    queryFn: listRubrics,
  });

  const recompute = useMutation({
    mutationFn: () => recomputeResult(id),
    onSuccess: () => {
      setRecomputed(true);
      void queryClient.invalidateQueries({ queryKey: ['recruiter', 'answers', id] });
      void queryClient.invalidateQueries({ queryKey: ['results', id] });
    },
  });

  if (answers.isLoading) return <Spinner label="Loading the answers" />;
  if (answers.isError) {
    return <Alert tone="error">{errorMessage(answers.error)}</Alert>;
  }

  const rows = answers.data ?? [];
  const pending = rows.filter((answer) => answer.requiresHumanReview);
  const activeRubrics = (rubrics.data ?? []).filter((rubric) => rubric.active);

  return (
    <section className="nrp-page nrp-stack">
      <header className="nrp-page-header">
        <div>
          <h1>Session review</h1>
          <p className="nrp-text-muted">
            {rows.length} answers · {pending.length} awaiting a human score
          </p>
        </div>
        <div className="nrp-actions">
          <Link className="nrp-button nrp-button--secondary" to={`/results/${id}`}>
            View the scored result
          </Link>
          <button
            type="button"
            className="nrp-button"
            disabled={recompute.isPending}
            onClick={() => recompute.mutate()}
          >
            {recompute.isPending ? 'Recomputing…' : 'Recompute the score'}
          </button>
        </div>
      </header>

      {recompute.isError ? (
        <Alert tone="error">{errorMessage(recompute.error)}</Alert>
      ) : null}
      {recomputed && !recompute.isPending && !recompute.isError ? (
        <Alert tone="success">The result has been recomputed.</Alert>
      ) : null}

      <ol className="nrp-stack">
        {rows.map((answer) => (
          <li key={answer.answerId} className="nrp-card nrp-stack">
            <header>
              <h2>
                {answer.displayOrder + 1}. {answer.publicRef}
              </h2>
              <p className="nrp-text-muted nrp-text-small">
                {[answer.section, answer.questionType, verdict(answer)]
                  .filter(Boolean)
                  .join(' · ')}
                {' · '}
                {answer.awardedScore == null
                  ? 'unscored'
                  : `${Number(answer.awardedScore).toFixed(2)} / ${Number(
                      answer.maxScore ?? 0,
                    ).toFixed(2)}`}
                {' · '}
                {answer.timeSpentSeconds}s
              </p>
            </header>

            <p>{answer.questionText}</p>

            <section>
              <h3>Candidate&apos;s answer</h3>
              {answer.answerText ? (
                <pre className="nrp-pre">{answer.answerText}</pre>
              ) : answer.booleanAnswer != null ? (
                <p>{answer.booleanAnswer ? 'True' : 'False'}</p>
              ) : (
                <p className="nrp-text-muted">No written answer recorded.</p>
              )}
            </section>

            {answer.expectedAnswer ? (
              <details>
                <summary>Model answer</summary>
                <pre className="nrp-pre">{answer.expectedAnswer}</pre>
              </details>
            ) : null}

            {answer.requiresHumanReview ? (
              <RubricScorer answerId={answer.answerId} rubrics={activeRubrics} />
            ) : null}
          </li>
        ))}
      </ol>

      {rows.length === 0 ? (
        <Alert tone="info">This session has no recorded answers.</Alert>
      ) : null}

      <InterviewFeedbackForm sessionId={id} />
    </section>
  );
}
