import { useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { getCoverage } from '../services/adminService';
import { errorMessage } from '../utils/errors';

const DIFFICULTIES = ['EASY', 'MEDIUM', 'HARD', 'EXPERT'] as const;

/**
 * Approved-question coverage against the per-skill targets.
 *
 * Skills are listed worst-first: the point of the report is to show what to
 * commission next, and a skill with no questions at all is the most urgent
 * case rather than an absent row.
 */
export default function AdminCoveragePage() {
  const coverage = useQuery({
    queryKey: ['admin', 'coverage'],
    queryFn: getCoverage,
  });

  if (coverage.isLoading) return <Spinner label="Loading the coverage report" />;
  if (coverage.isError) {
    return <Alert tone="error">{errorMessage(coverage.error)}</Alert>;
  }

  const data = coverage.data!;
  const skills = [...data.skills].sort(
    (a, b) => a.percentOfTarget - b.percentOfTarget,
  );

  return (
    <section className="nrp-page nrp-stack">
      <h1>Question coverage</h1>

      <ul className="nrp-stats">
        <li>
          <span className="nrp-stats__value">{data.totalApproved}</span>
          <span className="nrp-stats__label">Approved</span>
        </li>
        <li>
          <span className="nrp-stats__value">{data.totalPendingReview}</span>
          <span className="nrp-stats__label">Awaiting review</span>
        </li>
        <li>
          <span className="nrp-stats__value">{data.totalTarget}</span>
          <span className="nrp-stats__label">Target</span>
        </li>
        <li>
          <span className="nrp-stats__value">
            {data.skillsMeetingTarget}/{data.skillsTracked}
          </span>
          <span className="nrp-stats__label">Skills at target</span>
        </li>
      </ul>

      <table className="nrp-table">
        <caption className="nrp-visually-hidden">
          Approved questions per skill against target
        </caption>
        <thead>
          <tr>
            <th scope="col">Skill</th>
            <th scope="col">Category</th>
            <th scope="col">Approved</th>
            <th scope="col">Target</th>
            <th scope="col">Shortfall</th>
            <th scope="col">% of target</th>
            {DIFFICULTIES.map((level) => (
              <th key={level} scope="col">
                {level.charAt(0) + level.slice(1).toLowerCase()}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {skills.map((skill) => (
            <tr key={skill.skillId}>
              <th scope="row">{skill.skillName}</th>
              <td>{skill.categoryName ?? '—'}</td>
              <td>{skill.approvedCount}</td>
              <td>{skill.targetCount}</td>
              <td>{skill.shortfall === 0 ? '—' : skill.shortfall}</td>
              <td>
                {skill.percentOfTarget}%
                {skill.targetMet ? (
                  <span className="nrp-badge"> met</span>
                ) : null}
              </td>
              {DIFFICULTIES.map((level) => (
                <td key={level}>{skill.byDifficulty[level] ?? 0}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}
