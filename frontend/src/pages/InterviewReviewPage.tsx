import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import {
  getSession,
  reviewSession,
  submitSession,
} from '../services/assessmentService';
import { errorMessage } from '../utils/errors';

/**
 * The last screen before submission.
 *
 * Submission is deliberately two-step. It is irreversible, it closes the
 * clock, and the candidate has no way to tell from the runner alone how much
 * they left unanswered — so the counts are shown first and the confirmation
 * is a separate, explicit click.
 */
export default function InterviewReviewPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const [confirming, setConfirming] = useState(false);

  const session = useQuery({
    queryKey: ['assessments', id],
    queryFn: () => getSession(id),
    enabled: Boolean(id),
  });

  const states = useQuery({
    queryKey: ['assessments', id, 'review'],
    queryFn: () => reviewSession(id),
    enabled: Boolean(id),
  });

  const submit = useMutation({
    mutationFn: () => submitSession(id),
    onSuccess: () => navigate(`/results/${id}`),
  });

  if (session.isLoading || states.isLoading) {
    return <Spinner label="Loading your progress" />;
  }
  if (session.isError) return <Alert tone="error">{errorMessage(session.error)}</Alert>;
  if (states.isError) return <Alert tone="error">{errorMessage(states.error)}</Alert>;

  const rows = states.data ?? [];
  const answered = rows.filter((row) => row.status === 'ANSWERED').length;
  const flagged = rows.filter((row) => row.status === 'FLAGGED').length;
  const skipped = rows.filter((row) => row.status === 'SKIPPED').length;
  const untouched = rows.length - answered - flagged - skipped;
  const open = session.data?.status === 'IN_PROGRESS';

  return (
    <section className="nrp-page nrp-stack">
      <h1>Review before you submit</h1>
      <p className="nrp-text-muted">{session.data?.title}</p>

      <ul className="nrp-stats">
        <li>
          <span className="nrp-stats__value">{answered}</span>
          <span className="nrp-stats__label">Answered</span>
        </li>
        <li>
          <span className="nrp-stats__value">{flagged}</span>
          <span className="nrp-stats__label">Flagged</span>
        </li>
        <li>
          <span className="nrp-stats__value">{skipped}</span>
          <span className="nrp-stats__label">Skipped</span>
        </li>
        <li>
          <span className="nrp-stats__value">{untouched}</span>
          <span className="nrp-stats__label">Not attempted</span>
        </li>
      </ul>

      <table className="nrp-table">
        <caption className="nrp-visually-hidden">Every question and its state</caption>
        <thead>
          <tr>
            <th scope="col">#</th>
            <th scope="col">State</th>
            <th scope="col">Time spent</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.assessmentQuestionId}>
              <th scope="row">{row.displayOrder + 1}</th>
              <td>{row.status.toLowerCase()}</td>
              <td>{row.timeSpentSeconds}s</td>
            </tr>
          ))}
        </tbody>
      </table>

      {submit.isError ? <Alert tone="error">{errorMessage(submit.error)}</Alert> : null}

      {open ? (
        <div className="nrp-actions">
          <Link className="nrp-button nrp-button--secondary" to={`/interviews/${id}`}>
            Back to questions
          </Link>
          {confirming ? (
            <>
              <Alert tone="warning" title="This cannot be undone">
                {untouched + skipped > 0
                  ? `${untouched + skipped} question(s) will be scored as unanswered.`
                  : 'Every question has an answer recorded.'}
              </Alert>
              <button
                type="button"
                className="nrp-button"
                onClick={() => submit.mutate()}
                disabled={submit.isPending}
              >
                {submit.isPending ? 'Submitting…' : 'Yes, submit now'}
              </button>
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                onClick={() => setConfirming(false)}
              >
                Cancel
              </button>
            </>
          ) : (
            <button type="button" className="nrp-button" onClick={() => setConfirming(true)}>
              Submit interview
            </button>
          )}
        </div>
      ) : (
        <Alert tone="info">
          This interview has already been submitted.{' '}
          <Link to={`/results/${id}`}>View the result</Link>.
        </Alert>
      )}
    </section>
  );
}
