import { useState } from 'react';
import { Link } from 'react-router-dom';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { listQueue } from '../services/recruiterService';
import { errorMessage } from '../utils/errors';
import type { SessionStatus } from '../types/api';

const STATUSES: SessionStatus[] = [
  'CREATED',
  'IN_PROGRESS',
  'SUBMITTED',
  'SCORED',
  'ABANDONED',
  'EXPIRED',
];

const PAGE_SIZE = 20;

/** The recruiter's review queue (spec §12, page 23). */
export default function RecruiterQueuePage() {
  const [status, setStatus] = useState<SessionStatus | ''>('');
  const [page, setPage] = useState(0);

  const queue = useQuery({
    queryKey: ['recruiter', 'queue', status, page],
    queryFn: () =>
      listQueue({
        page,
        size: PAGE_SIZE,
        sort: ['createdAt,desc'],
        ...(status ? { status } : {}),
      }),
    // Without this the table unmounts on every page change and the viewport
    // jumps back to the top mid-review.
    placeholderData: keepPreviousData,
  });

  function changeStatus(next: SessionStatus | '') {
    setStatus(next);
    setPage(0);
  }

  return (
    <section className="nrp-page nrp-stack">
      <h1>Review queue</h1>

      <div className="nrp-field">
        <label htmlFor="queue-status">Status</label>
        <select
          id="queue-status"
          className="nrp-select"
          value={status}
          onChange={(event) => changeStatus(event.target.value as SessionStatus | '')}
        >
          <option value="">All statuses</option>
          {STATUSES.map((value) => (
            <option key={value} value={value}>
              {value}
            </option>
          ))}
        </select>
      </div>

      {queue.isLoading ? <Spinner label="Loading the queue" /> : null}
      {queue.isError ? <Alert tone="error">{errorMessage(queue.error)}</Alert> : null}

      {queue.data ? (
        queue.data.totalElements === 0 ? (
          <Alert tone="info">No sessions match this filter.</Alert>
        ) : (
          <>
            <table className="nrp-table">
              <caption className="nrp-visually-hidden">
                Candidate sessions awaiting review
              </caption>
              <thead>
                <tr>
                  <th scope="col">Candidate</th>
                  <th scope="col">Interview</th>
                  <th scope="col">Status</th>
                  <th scope="col">Score</th>
                  <th scope="col">Review</th>
                  <th scope="col">
                    <span className="nrp-visually-hidden">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {queue.data.content.map((row) => (
                  <tr key={row.sessionId}>
                    <th scope="row">
                      {row.candidateName}
                      <span className="nrp-text-muted nrp-text-small">
                        {' '}
                        {row.candidateEmail}
                      </span>
                    </th>
                    <td>
                      {row.title}
                      {row.jobRoleTitle ? (
                        <span className="nrp-text-muted nrp-text-small">
                          {' '}
                          · {row.jobRoleTitle}
                        </span>
                      ) : null}
                    </td>
                    <td>{row.status}</td>
                    <td>
                      {row.scored && row.overallPercentage != null
                        ? `${Number(row.overallPercentage).toFixed(1)}%`
                        : 'Not scored'}
                    </td>
                    <td>
                      {row.requiresHumanReview ? (
                        <span className="nrp-badge nrp-badge--warning">
                          Needs review
                        </span>
                      ) : (
                        <span className="nrp-text-muted">—</span>
                      )}
                    </td>
                    <td>
                      <Link to={`/recruiter/sessions/${row.sessionId}`}>Open</Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            <div className="nrp-actions">
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={queue.data.first}
                onClick={() => setPage((current) => Math.max(0, current - 1))}
              >
                Previous
              </button>
              <span className="nrp-text-muted">
                Page {queue.data.page + 1} of {Math.max(1, queue.data.totalPages)}
              </span>
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={queue.data.last}
                onClick={() => setPage((current) => current + 1)}
              >
                Next
              </button>
            </div>
          </>
        )
      ) : null}
    </section>
  );
}
