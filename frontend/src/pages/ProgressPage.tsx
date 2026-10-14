import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { useAuth } from '../hooks/useAuth';
import { getProgressHistory } from '../services/resultService';
import { getMyProgress } from '../services/candidateService';
import { errorMessage } from '../utils/errors';

function toNumber(value?: string | number | null): number | null {
  return value == null ? null : Number(value);
}

/**
 * The candidate's score trend plus their current skill gaps.
 *
 * The chart is plotted from the server's progress history rather than from
 * the session list: a session that was abandoned or is still open has no
 * score, and including it would put a misleading gap in the line.
 */
export default function ProgressPage() {
  const { user } = useAuth();
  const candidateId = user?.id ?? '';

  const history = useQuery({
    queryKey: ['progress', candidateId],
    queryFn: () => getProgressHistory(candidateId),
    enabled: Boolean(candidateId),
  });

  const progress = useQuery({
    queryKey: ['candidates', 'me', 'progress'],
    queryFn: getMyProgress,
    enabled: Boolean(candidateId),
  });

  if (history.isLoading) return <Spinner label="Loading your progress" />;
  if (history.isError) {
    return <Alert tone="error">{errorMessage(history.error)}</Alert>;
  }

  const points = history.data ?? [];
  const chartData = points.map((point) => ({
    label: new Date(point.completedAt).toLocaleDateString(),
    overall: toNumber(point.overallPercentage),
    objective: toNumber(point.objectivePercentage),
    coding: toNumber(point.codingPercentage),
    behavioral: toNumber(point.behavioralPercentage),
  }));

  return (
    <section className="nrp-page nrp-stack">
      <h1>Your progress</h1>

      {points.length === 0 ? (
        <Alert tone="info">
          No scored interviews yet.{' '}
          <Link to="/interviews/new">Take your first one</Link>.
        </Alert>
      ) : (
        <>
          <div className="nrp-chart" role="img" aria-label="Score trend over time">
            <ResponsiveContainer width="100%" height={300}>
              <LineChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="label" />
                <YAxis domain={[0, 100]} unit="%" />
                <Tooltip />
                <Line type="monotone" dataKey="overall" name="Overall" strokeWidth={2} />
                <Line type="monotone" dataKey="objective" name="Objective" />
                <Line type="monotone" dataKey="coding" name="Coding" />
                <Line type="monotone" dataKey="behavioral" name="Behavioral" />
              </LineChart>
            </ResponsiveContainer>
          </div>

          <table className="nrp-table">
            <caption className="nrp-visually-hidden">
              Every scored interview, newest last
            </caption>
            <thead>
              <tr>
                <th scope="col">Interview</th>
                <th scope="col">Completed</th>
                <th scope="col">Overall</th>
                <th scope="col">Readiness</th>
                <th scope="col">
                  <span className="nrp-visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {points.map((point) => (
                <tr key={point.sessionId}>
                  <th scope="row">{point.title}</th>
                  <td>{new Date(point.completedAt).toLocaleDateString()}</td>
                  <td>
                    {point.overallPercentage == null
                      ? '—'
                      : `${Number(point.overallPercentage).toFixed(1)}%`}
                  </td>
                  <td>{point.readinessLevel ?? '—'}</td>
                  <td>
                    <Link to={`/results/${point.sessionId}`}>View</Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      <h2>Skill gaps</h2>
      {progress.isLoading ? <Spinner label="Loading your skill gaps" /> : null}
      {progress.isError ? (
        <Alert tone="error">{errorMessage(progress.error)}</Alert>
      ) : null}
      {progress.data && progress.data.gaps.length === 0 ? (
        <p className="nrp-text-muted">
          No gaps recorded against your target role.
        </p>
      ) : null}
      {progress.data && progress.data.gaps.length > 0 ? (
        <>
          <p className="nrp-text-muted">
            {progress.data.requirementsMet} of {progress.data.requiredSkillCount}{' '}
            required skills declared ({progress.data.readinessPercent}% ready).
          </p>
          <table className="nrp-table">
            <caption className="nrp-visually-hidden">
              Skills your target role expects
            </caption>
            <thead>
              <tr>
                <th scope="col">Skill</th>
                <th scope="col">Code</th>
                <th scope="col">Status</th>
              </tr>
            </thead>
            <tbody>
              {progress.data.gaps.map((gap) => (
                <tr key={gap.skillId}>
                  <th scope="row">{gap.skillName}</th>
                  <td>{gap.skillCode}</td>
                  <td>{gap.met ? 'Declared' : 'Missing'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      ) : null}
    </section>
  );
}
