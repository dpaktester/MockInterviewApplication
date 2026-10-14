import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import {
  downloadResultExport,
  getResult,
  type ExportFormat,
} from '../services/resultService';
import { errorMessage } from '../utils/errors';
import type { BucketScore, SectionScore, SkillScore } from '../types/api';

function pct(value?: string | number | null): string {
  if (value == null) return '—';
  return `${Number(value).toFixed(1)}%`;
}

function num(value?: string | number | null): string {
  if (value == null) return '—';
  return Number(value).toFixed(2);
}

function duration(totalSeconds: number): string {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}m ${seconds}s`;
}

/** The scored report for one interview. */
export default function ResultPage() {
  const { id = '' } = useParams();
  const [downloadError, setDownloadError] = useState<string | null>(null);

  const result = useQuery({
    queryKey: ['results', id],
    queryFn: () => getResult(id),
    enabled: Boolean(id),
  });

  async function download(format: ExportFormat) {
    try {
      const blob = await downloadResultExport(id, format);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = `next-round-prep-result-${id}.${format}`;
      anchor.click();
      URL.revokeObjectURL(url);
      setDownloadError(null);
    } catch (error) {
      setDownloadError(errorMessage(error));
    }
  }

  if (result.isLoading) return <Spinner label="Loading your result" />;
  if (result.isError) return <Alert tone="error">{errorMessage(result.error)}</Alert>;

  const data = result.data!;
  const sections: SectionScore[] = [data.objective, data.coding, data.behavioral];

  return (
    <section className="nrp-page nrp-stack">
      <header className="nrp-page-header">
        <div>
          <h1>{data.sessionTitle}</h1>
          <p className="nrp-text-muted">
            Scored {new Date(data.computedAt).toLocaleString()}
          </p>
        </div>
        <div className="nrp-actions">
          <button
            type="button"
            className="nrp-button nrp-button--secondary"
            onClick={() => void download('csv')}
          >
            Export CSV
          </button>
          <button
            type="button"
            className="nrp-button nrp-button--secondary"
            onClick={() => void download('pdf')}
          >
            Export PDF
          </button>
        </div>
      </header>

      {downloadError ? <Alert tone="error">{downloadError}</Alert> : null}

      {data.requiresHumanReview ? (
        <Alert tone="warning" title="Provisional score">
          Some written answers are still awaiting a human reviewer, so this
          score may change.
        </Alert>
      ) : null}

      <ul className="nrp-stats">
        <li>
          <span className="nrp-stats__value">{pct(data.overallPercentage)}</span>
          <span className="nrp-stats__label">Overall</span>
        </li>
        <li>
          <span className="nrp-stats__value">
            {data.readinessLabel ?? data.readinessLevel ?? '—'}
          </span>
          <span className="nrp-stats__label">Readiness</span>
        </li>
        <li>
          <span className="nrp-stats__value">
            {data.questionsAttempted}/{data.questionsTotal}
          </span>
          <span className="nrp-stats__label">Attempted</span>
        </li>
        <li>
          <span className="nrp-stats__value">{duration(data.totalTimeSeconds)}</span>
          <span className="nrp-stats__label">Time spent</span>
        </li>
      </ul>

      {data.readinessGuidance ? (
        <Alert tone="info">{data.readinessGuidance}</Alert>
      ) : null}

      <h2>Sections</h2>
      <table className="nrp-table">
        <caption className="nrp-visually-hidden">Score by section</caption>
        <thead>
          <tr>
            <th scope="col">Section</th>
            <th scope="col">Score</th>
            <th scope="col">Percentage</th>
            <th scope="col">Weight</th>
            <th scope="col">Contribution</th>
          </tr>
        </thead>
        <tbody>
          {sections.map((section) => (
            <tr key={section.section}>
              <th scope="row">{section.section}</th>
              <td>
                {section.selected
                  ? `${num(section.score)} / ${num(section.maxScore)}`
                  : 'Not selected'}
              </td>
              <td>{section.selected ? pct(section.percentage) : '—'}</td>
              <td>{section.selected ? pct(section.normalizedWeight) : '—'}</td>
              <td>{section.selected ? num(section.weightedContribution) : '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>

      {data.skillScores.length > 0 ? (
        <>
          <h2>Skills</h2>
          <BucketTable
            caption="Score by skill"
            heading="Skill"
            rows={data.skillScores.map((skill: SkillScore) => ({
              label: skill.skillName,
              percentage: skill.percentage,
              questionsAttempted: skill.questionsAttempted,
              questionsCorrect: skill.questionsCorrect,
            }))}
          />
        </>
      ) : null}

      {data.topicScores.length > 0 ? (
        <>
          <h2>Topics</h2>
          <BucketTable
            caption="Score by topic"
            heading="Topic"
            rows={data.topicScores}
          />
        </>
      ) : null}

      {data.difficultyScores.length > 0 ? (
        <>
          <h2>Difficulty</h2>
          <BucketTable
            caption="Score by difficulty"
            heading="Difficulty"
            rows={data.difficultyScores}
          />
        </>
      ) : null}

      <div className="nrp-grid">
        <ListCard title="Strengths" items={data.strengths} empty="None identified yet." />
        <ListCard
          title="Areas to improve"
          items={data.improvementAreas}
          empty="Nothing flagged."
        />
        <ListCard
          title="Recommended topics"
          items={data.recommendedTopics}
          empty="No recommendations."
        />
      </div>

      {data.codeQualityFeedback.length > 0 ? (
        <ListCard
          title="Code quality notes"
          items={data.codeQualityFeedback}
          empty=""
        />
      ) : null}

      {data.suggestedPractice.length > 0 ? (
        <>
          <h2>Suggested practice</h2>
          <ul className="nrp-stack">
            {data.suggestedPractice.map((item) => (
              <li key={item.questionId} className="nrp-card">
                <strong>{item.publicRef}</strong> {item.questionText}
                <p className="nrp-text-muted nrp-text-small">
                  {[item.skill, item.topic, item.difficulty]
                    .filter(Boolean)
                    .join(' · ')}
                  {item.reason ? ` — ${item.reason}` : ''}
                </p>
              </li>
            ))}
          </ul>
        </>
      ) : null}

      <details>
        <summary>How this score was calculated</summary>
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">Calculation steps</caption>
          <thead>
            <tr>
              <th scope="col">Step</th>
              <th scope="col">Formula</th>
              <th scope="col">Result</th>
            </tr>
          </thead>
          <tbody>
            {data.calculation.map((step, index) => (
              <tr key={`${step.label}-${index}`}>
                <th scope="row">{step.label}</th>
                <td>
                  {step.formula}
                  {step.note ? (
                    <span className="nrp-text-muted nrp-text-small"> ({step.note})</span>
                  ) : null}
                </td>
                <td>{step.result}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>

      <Alert tone="info" title="About this score">
        {data.disclaimer}
      </Alert>

      <p>
        <Link to="/progress">See how this compares with your earlier attempts</Link>
      </p>
    </section>
  );
}

interface BucketRow {
  label: string;
  percentage?: string | number | null;
  questionsAttempted: number;
  questionsCorrect: number;
}

function BucketTable({
  caption,
  heading,
  rows,
}: {
  caption: string;
  heading: string;
  rows: BucketRow[] | BucketScore[];
}) {
  return (
    <table className="nrp-table">
      <caption className="nrp-visually-hidden">{caption}</caption>
      <thead>
        <tr>
          <th scope="col">{heading}</th>
          <th scope="col">Percentage</th>
          <th scope="col">Correct</th>
          <th scope="col">Attempted</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((row) => (
          <tr key={row.label}>
            <th scope="row">{row.label}</th>
            <td>{pct(row.percentage)}</td>
            <td>{row.questionsCorrect}</td>
            <td>{row.questionsAttempted}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function ListCard({
  title,
  items,
  empty,
}: {
  title: string;
  items: string[];
  empty: string;
}) {
  return (
    <section className="nrp-card">
      <h3>{title}</h3>
      {items.length === 0 ? (
        <p className="nrp-text-muted">{empty}</p>
      ) : (
        <ul>
          {items.map((item) => (
            <li key={item}>{item}</li>
          ))}
        </ul>
      )}
    </section>
  );
}
