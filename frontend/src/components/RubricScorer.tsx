import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import { listRubricScores, saveRubricScore } from '../services/recruiterService';
import { errorMessage } from '../utils/errors';
import type { Rubric } from '../types/api';

interface RubricScorerProps {
  answerId: string;
  rubrics: Rubric[];
}

/**
 * Scores one answer against a rubric.
 *
 * Evidence is mandatory (the server enforces a 10-character minimum): a score
 * with no quoted justification is not reviewable later, and these scores feed
 * a result the candidate sees.
 */
export default function RubricScorer({ answerId, rubrics }: RubricScorerProps) {
  const queryClient = useQueryClient();
  const [rubricId, setRubricId] = useState('');
  const [score, setScore] = useState('');
  const [evidence, setEvidence] = useState('');
  const [rationale, setRationale] = useState('');

  const existing = useQuery({
    queryKey: ['rubric-scores', answerId],
    queryFn: () => listRubricScores(answerId),
  });

  const save = useMutation({
    mutationFn: () =>
      saveRubricScore(answerId, {
        rubricId,
        score: Number(score),
        evidence,
        ...(rationale ? { rationale } : {}),
      }),
    onSuccess: () => {
      setEvidence('');
      setRationale('');
      setScore('');
      void queryClient.invalidateQueries({ queryKey: ['rubric-scores', answerId] });
    },
  });

  const selected = rubrics.find((rubric) => rubric.id === rubricId);
  const canSubmit =
    rubricId !== '' && score !== '' && evidence.trim().length >= 10;

  return (
    <section className="nrp-stack">
      <h3>Rubric scoring</h3>

      {existing.data && existing.data.length > 0 ? (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">Scores already recorded</caption>
          <thead>
            <tr>
              <th scope="col">Competency</th>
              <th scope="col">Score</th>
              <th scope="col">Evidence</th>
            </tr>
          </thead>
          <tbody>
            {existing.data.map((row) => (
              <tr key={row.id}>
                <th scope="row">{row.rubricName}</th>
                <td>
                  {Number(row.score).toFixed(2)} / {Number(row.maxScore).toFixed(2)}
                  {row.aiAssisted ? ' (AI-assisted)' : ''}
                </td>
                <td>{row.evidence}</td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : null}

      {rubrics.length === 0 ? (
        <p className="nrp-text-muted">No active rubrics are configured.</p>
      ) : (
        <form
          className="nrp-stack"
          onSubmit={(event) => {
            event.preventDefault();
            if (canSubmit) save.mutate();
          }}
        >
          <div className="nrp-field">
            <label htmlFor={`rubric-${answerId}`}>Rubric</label>
            <select
              id={`rubric-${answerId}`}
              className="nrp-select"
              value={rubricId}
              onChange={(event) => setRubricId(event.target.value)}
            >
              <option value="">Choose a rubric</option>
              {rubrics.map((rubric) => (
                <option key={rubric.id} value={rubric.id}>
                  {rubric.competency} — {rubric.name}
                </option>
              ))}
            </select>
            {selected?.description ? (
              <p className="nrp-text-muted nrp-text-small">{selected.description}</p>
            ) : null}
          </div>

          <div className="nrp-field">
            <label htmlFor={`score-${answerId}`}>
              Score{selected ? ` (0 – ${Number(selected.maxScore).toFixed(2)})` : ''}
            </label>
            <input
              id={`score-${answerId}`}
              className="nrp-input"
              type="number"
              min={0}
              max={selected ? Number(selected.maxScore) : undefined}
              step="0.25"
              value={score}
              onChange={(event) => setScore(event.target.value)}
            />
          </div>

          <div className="nrp-field">
            <label htmlFor={`evidence-${answerId}`}>
              Evidence from the answer
            </label>
            <textarea
              id={`evidence-${answerId}`}
              className="nrp-textarea"
              rows={3}
              maxLength={4000}
              value={evidence}
              onChange={(event) => setEvidence(event.target.value)}
            />
            <p className="nrp-text-muted nrp-text-small">
              At least 10 characters. Quote what in the answer justifies this
              score.
            </p>
          </div>

          <div className="nrp-field">
            <label htmlFor={`rationale-${answerId}`}>Rationale (optional)</label>
            <textarea
              id={`rationale-${answerId}`}
              className="nrp-textarea"
              rows={2}
              maxLength={4000}
              value={rationale}
              onChange={(event) => setRationale(event.target.value)}
            />
          </div>

          {save.isError ? <Alert tone="error">{errorMessage(save.error)}</Alert> : null}
          {save.isSuccess ? <Alert tone="success">Score saved.</Alert> : null}

          <div className="nrp-actions">
            <button
              type="submit"
              className="nrp-button"
              disabled={!canSubmit || save.isPending}
            >
              {save.isPending ? 'Saving…' : 'Save the score'}
            </button>
          </div>
        </form>
      )}
    </section>
  );
}
