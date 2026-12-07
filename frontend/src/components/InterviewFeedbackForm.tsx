import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import {
  getInterviewFeedback,
  saveInterviewFeedback,
} from '../services/recruiterService';
import { errorMessage } from '../utils/errors';
import type { Recommendation } from '../types/api';

const RECOMMENDATIONS: { value: Recommendation; label: string }[] = [
  { value: 'STRONG_YES', label: 'Strong yes' },
  { value: 'YES', label: 'Yes' },
  { value: 'NEUTRAL', label: 'Neutral' },
  { value: 'NO', label: 'No' },
  { value: 'STRONG_NO', label: 'Strong no' },
];

/**
 * The recruiter's confidential write-up.
 *
 * The server returns a list because an administrator can read every
 * recruiter's note on a session; a recruiter only ever gets their own, so the
 * form seeds from the first entry and the PUT upserts it.
 */
export default function InterviewFeedbackForm({ sessionId }: { sessionId: string }) {
  const queryClient = useQueryClient();
  const [recommendation, setRecommendation] = useState<Recommendation>('NEUTRAL');
  const [strengths, setStrengths] = useState('');
  const [concerns, setConcerns] = useState('');
  const [notes, setNotes] = useState('');

  const feedback = useQuery({
    queryKey: ['feedback', 'interview', sessionId],
    queryFn: () => getInterviewFeedback(sessionId),
  });

  const existing = feedback.data?.[0];

  useEffect(() => {
    if (!existing) return;
    setRecommendation(existing.overallRecommendation);
    setStrengths(existing.strengths ?? '');
    setConcerns(existing.concerns ?? '');
    setNotes(existing.notes ?? '');
  }, [existing]);

  const save = useMutation({
    mutationFn: () =>
      saveInterviewFeedback(sessionId, {
        overallRecommendation: recommendation,
        strengths,
        concerns,
        notes,
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({
        queryKey: ['feedback', 'interview', sessionId],
      }),
  });

  return (
    <section className="nrp-card nrp-stack">
      <h2>Your write-up</h2>
      <p className="nrp-text-muted nrp-text-small">
        Confidential. The candidate never sees this, and neither does another
        recruiter.
      </p>

      <form
        className="nrp-stack"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate();
        }}
      >
        <div className="nrp-field">
          <label htmlFor="recommendation">Overall recommendation</label>
          <select
            id="recommendation"
            className="nrp-select"
            value={recommendation}
            onChange={(event) =>
              setRecommendation(event.target.value as Recommendation)
            }
          >
            {RECOMMENDATIONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        </div>

        <div className="nrp-field">
          <label htmlFor="strengths">Strengths</label>
          <textarea
            id="strengths"
            className="nrp-textarea"
            rows={3}
            maxLength={10000}
            value={strengths}
            onChange={(event) => setStrengths(event.target.value)}
          />
        </div>

        <div className="nrp-field">
          <label htmlFor="concerns">Concerns</label>
          <textarea
            id="concerns"
            className="nrp-textarea"
            rows={3}
            maxLength={10000}
            value={concerns}
            onChange={(event) => setConcerns(event.target.value)}
          />
        </div>

        <div className="nrp-field">
          <label htmlFor="notes">Notes</label>
          <textarea
            id="notes"
            className="nrp-textarea"
            rows={3}
            maxLength={10000}
            value={notes}
            onChange={(event) => setNotes(event.target.value)}
          />
        </div>

        {save.isError ? <Alert tone="error">{errorMessage(save.error)}</Alert> : null}
        {save.isSuccess ? <Alert tone="success">Write-up saved.</Alert> : null}

        <div className="nrp-actions">
          <button type="submit" className="nrp-button" disabled={save.isPending}>
            {save.isPending ? 'Saving…' : 'Save the write-up'}
          </button>
        </div>
      </form>
    </section>
  );
}
