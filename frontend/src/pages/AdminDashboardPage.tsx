import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { getStats } from '../services/adminService';
import { errorMessage } from '../utils/errors';

function Counts({ title, counts }: { title: string; counts: Record<string, number> }) {
  const entries = Object.entries(counts).sort(([a], [b]) => a.localeCompare(b));
  return (
    <section className="nrp-card">
      <h3>{title}</h3>
      {entries.length === 0 ? (
        <p className="nrp-text-muted">Nothing recorded yet.</p>
      ) : (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">{title}</caption>
          <tbody>
            {entries.map(([label, count]) => (
              <tr key={label}>
                <th scope="row">{label}</th>
                <td>{count}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}

/** The administrator dashboard: counters only, never personal data. */
export default function AdminDashboardPage() {
  const stats = useQuery({ queryKey: ['admin', 'stats'], queryFn: getStats });

  if (stats.isLoading) return <Spinner label="Loading platform statistics" />;
  if (stats.isError) return <Alert tone="error">{errorMessage(stats.error)}</Alert>;

  const data = stats.data!;

  return (
    <section className="nrp-page nrp-stack">
      <h1>Administration</h1>

      <ul className="nrp-stats">
        <li>
          <span className="nrp-stats__value">{data.totalUsers}</span>
          <span className="nrp-stats__label">Users</span>
        </li>
        <li>
          <span className="nrp-stats__value">{data.totalQuestions}</span>
          <span className="nrp-stats__label">Questions</span>
        </li>
        <li>
          <span className="nrp-stats__value">{data.totalSessions}</span>
          <span className="nrp-stats__label">Sessions</span>
        </li>
        <li>
          <span className="nrp-stats__value">{data.completedSessions}</span>
          <span className="nrp-stats__label">Completed</span>
        </li>
        <li>
          <span className="nrp-stats__value">{data.totalCodeSubmissions}</span>
          <span className="nrp-stats__label">Code submissions</span>
        </li>
        <li>
          <span className="nrp-stats__value">{data.auditEventsLast24h}</span>
          <span className="nrp-stats__label">Audit events (24h)</span>
        </li>
      </ul>

      <div className="nrp-grid">
        <Counts title="Users by role" counts={data.usersByRole} />
        <Counts title="Questions by review status" counts={data.questionsByReviewStatus} />
        <Counts title="Sessions by status" counts={data.sessionsByStatus} />
      </div>

      <h2>Weakest question coverage</h2>
      {data.weakestCoverage.length === 0 ? (
        <p className="nrp-text-muted">Every tracked skill meets its target.</p>
      ) : (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">
            Skills with the fewest approved questions
          </caption>
          <thead>
            <tr>
              <th scope="col">Skill</th>
              <th scope="col">Code</th>
              <th scope="col">Approved questions</th>
            </tr>
          </thead>
          <tbody>
            {data.weakestCoverage.map((row) => (
              <tr key={row.skillCode}>
                <th scope="row">{row.skillName}</th>
                <td>{row.skillCode}</td>
                <td>{row.approvedQuestions}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <nav className="nrp-actions">
        <Link className="nrp-button nrp-button--secondary" to="/admin/questions">
          Question bank
        </Link>
        <Link className="nrp-button nrp-button--secondary" to="/admin/questions/review">
          Review queue
        </Link>
        <Link className="nrp-button nrp-button--secondary" to="/admin/import">
          Bulk import
        </Link>
        <Link className="nrp-button nrp-button--secondary" to="/admin/coverage">
          Coverage report
        </Link>
        <Link className="nrp-button nrp-button--secondary" to="/admin/users">
          Users
        </Link>
        <Link className="nrp-button nrp-button--secondary" to="/admin/audit">
          Audit log
        </Link>
        <Link className="nrp-button nrp-button--secondary" to="/admin/settings">
          Settings
        </Link>
      </nav>
    </section>
  );
}
