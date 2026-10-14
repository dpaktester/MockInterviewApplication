import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { listSessions } from '../services/assessmentService';
import { errorMessage } from '../utils/errors';
import type { Session } from '../types/api';

function formatDate(value?: string | null): string {
  if (!value) return '—';
  return new Date(value).toLocaleString();
}

/** Where a session should take the candidate, given its status. */
function destination(session: Session): { to: string; label: string } {
  switch (session.status) {
    case 'CREATED':
      return { to: `/interviews/${session.id}`, label: 'Start' };
    case 'IN_PROGRESS':
      return { to: `/interviews/${session.id}`, label: 'Resume' };
    case 'SUBMITTED':
    case 'SCORED':
      return { to: `/results/${session.id}`, label: 'View result' };
    default:
      return { to: `/interviews/${session.id}`, label: 'Open' };
  }
}

export default function InterviewListPage() {
  const sessions = useQuery({
    queryKey: ['assessments', 'list'],
    queryFn: () => listSessions({ size: 50, sort: ['createdAt,desc'] }),
  });

  return (
    <section className="nrp-page nrp-stack">
      <header className="nrp-page-header">
        <h1>Your interviews</h1>
        <Link className="nrp-button" to="/interviews/new">
          New interview
        </Link>
      </header>

      {sessions.isLoading ? <Spinner label="Loading your interviews" /> : null}
      {sessions.isError ? (
        <Alert tone="error">{errorMessage(sessions.error)}</Alert>
      ) : null}

      {sessions.data && sessions.data.content.length === 0 ? (
        <Alert tone="info">
          You have not taken an interview yet. Start one to see how ready you are.
        </Alert>
      ) : null}

      {sessions.data && sessions.data.content.length > 0 ? (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">Your interview sessions</caption>
          <thead>
            <tr>
              <th scope="col">Interview</th>
              <th scope="col">Status</th>
              <th scope="col">Questions</th>
              <th scope="col">Created</th>
              <th scope="col">Submitted</th>
              <th scope="col">
                <span className="nrp-visually-hidden">Actions</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {sessions.data.content.map((session) => {
              const target = destination(session);
              return (
                <tr key={session.id}>
                  <th scope="row">{session.title}</th>
                  <td>{session.status.replace('_', ' ')}</td>
                  <td>{session.totalQuestions}</td>
                  <td>{formatDate(session.createdAt)}</td>
                  <td>{formatDate(session.submittedAt)}</td>
                  <td>
                    <Link to={target.to}>{target.label}</Link>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      ) : null}
    </section>
  );
}
