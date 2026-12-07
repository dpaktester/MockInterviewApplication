import { useMemo } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { listQueue } from '../services/recruiterService';
import { errorMessage } from '../utils/errors';
import type { RecruiterSession } from '../types/api';

interface CandidateRow {
  candidateId: string;
  candidateName: string;
  candidateEmail: string;
  sessions: number;
  scored: number;
  needsReview: number;
  bestPercentage: number | null;
  latestAt: string;
}

/**
 * The recruiter's candidate roster.
 *
 * There is no candidate-list endpoint, and adding one would widen what a
 * recruiter can enumerate beyond the sessions they are already entitled to
 * see. So the roster is folded from the review queue instead: every candidate
 * shown here is one the server has already disclosed.
 */
function fold(sessions: RecruiterSession[]): CandidateRow[] {
  const byCandidate = new Map<string, CandidateRow>();

  for (const session of sessions) {
    const percentage =
      session.overallPercentage == null ? null : Number(session.overallPercentage);
    const existing = byCandidate.get(session.candidateId);

    if (!existing) {
      byCandidate.set(session.candidateId, {
        candidateId: session.candidateId,
        candidateName: session.candidateName,
        candidateEmail: session.candidateEmail,
        sessions: 1,
        scored: session.scored ? 1 : 0,
        needsReview: session.requiresHumanReview ? 1 : 0,
        bestPercentage: percentage,
        latestAt: session.createdAt,
      });
      continue;
    }

    existing.sessions += 1;
    if (session.scored) existing.scored += 1;
    if (session.requiresHumanReview) existing.needsReview += 1;
    if (percentage != null) {
      existing.bestPercentage =
        existing.bestPercentage == null
          ? percentage
          : Math.max(existing.bestPercentage, percentage);
    }
    if (session.createdAt > existing.latestAt) existing.latestAt = session.createdAt;
  }

  return [...byCandidate.values()].sort((a, b) =>
    a.candidateName.localeCompare(b.candidateName),
  );
}

export default function RecruiterCandidatesPage() {
  const queue = useQuery({
    queryKey: ['recruiter', 'queue', 'roster'],
    // A generous page: the roster is only meaningful if it covers the whole
    // queue, and paging it per candidate would be misleading.
    queryFn: () => listQueue({ page: 0, size: 200, sort: ['createdAt,desc'] }),
  });

  const rows = useMemo(() => fold(queue.data?.content ?? []), [queue.data]);

  if (queue.isLoading) return <Spinner label="Loading candidates" />;
  if (queue.isError) return <Alert tone="error">{errorMessage(queue.error)}</Alert>;

  return (
    <section className="nrp-page nrp-stack">
      <h1>Candidates</h1>

      {queue.data && queue.data.totalPages > 1 ? (
        <Alert tone="info">
          Showing the {queue.data.content.length} most recent sessions of{' '}
          {queue.data.totalElements}.
        </Alert>
      ) : null}

      {rows.length === 0 ? (
        <Alert tone="info">No candidates have sessions in your organisation yet.</Alert>
      ) : (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">
            Candidates with sessions in your organisation
          </caption>
          <thead>
            <tr>
              <th scope="col">Candidate</th>
              <th scope="col">Sessions</th>
              <th scope="col">Scored</th>
              <th scope="col">Best score</th>
              <th scope="col">Awaiting review</th>
              <th scope="col">
                <span className="nrp-visually-hidden">Actions</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.candidateId}>
                <th scope="row">
                  {row.candidateName}
                  <span className="nrp-text-muted nrp-text-small">
                    {' '}
                    {row.candidateEmail}
                  </span>
                </th>
                <td>{row.sessions}</td>
                <td>{row.scored}</td>
                <td>
                  {row.bestPercentage == null
                    ? '—'
                    : `${row.bestPercentage.toFixed(1)}%`}
                </td>
                <td>{row.needsReview === 0 ? '—' : row.needsReview}</td>
                <td>
                  <Link to="/recruiter/queue">Open the queue</Link>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}
