import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { createSession, startSession } from '../services/assessmentService';
import { getMyProfile } from '../services/candidateService';
import { errorMessage } from '../utils/errors';
import type { SectionType } from '../types/api';

const DURATIONS = [15, 20, 30, 45];

const SECTIONS: { value: SectionType; label: string; hint: string }[] = [
  {
    value: 'OBJECTIVE',
    label: 'Objective questions',
    hint: 'Multiple choice and short answers, scored immediately.',
  },
  {
    value: 'CODING',
    label: 'Coding problems',
    hint: 'Solved in the IDE and run against test cases.',
  },
  {
    value: 'BEHAVIORAL',
    label: 'Behavioral questions',
    hint: 'Scored against a rubric; may need a human reviewer.',
  },
];

/**
 * Focused practice on one skill at a time.
 *
 * A practice run is a real session in PRACTICE mode rather than a separate
 * mechanism, so an attempt here is scored by the same engine and shows up in
 * your progress history. It is short and single-skill by design — the full
 * mock interview lives behind "Start an interview".
 */
export default function PracticePage() {
  const navigate = useNavigate();
  const [skillId, setSkillId] = useState('');
  const [section, setSection] = useState<SectionType>('OBJECTIVE');
  const [durationMinutes, setDurationMinutes] = useState(20);

  const profile = useQuery({ queryKey: ['candidate', 'profile'], queryFn: getMyProfile });

  const start = useMutation({
    mutationFn: async () => {
      const created = await createSession({
        jobRoleId: profile.data!.targetJobRoleId!,
        experienceYears: profile.data!.experienceYears,
        experienceMonths: profile.data!.experienceMonths,
        skillIds: [skillId],
        durationMinutes,
        sectionTypes: [section],
        mode: 'PRACTICE',
        difficultyPreference: 'ADAPTIVE',
      });
      // Practice has no configuration review step, so the session is started
      // here rather than leaving it CREATED for the runner to pick up.
      await startSession(created.id);
      return created;
    },
    onSuccess: (session) => navigate(`/interviews/${session.id}`),
  });

  if (profile.isLoading) return <Spinner label="Loading your profile" />;
  if (profile.isError) {
    return <Alert tone="error">{errorMessage(profile.error)}</Alert>;
  }

  const candidate = profile.data!;
  const skills = candidate.skills;

  if (!candidate.targetJobRoleId) {
    return (
      <section className="nrp-page nrp-stack">
        <h1>Practice</h1>
        <Alert tone="info" title="Choose a target role first">
          Practice questions are selected against a role. Set your target role
          on your profile and come back.
        </Alert>
        <div className="nrp-actions">
          <button
            type="button"
            className="nrp-button"
            onClick={() => navigate('/profile')}
          >
            Go to my profile
          </button>
        </div>
      </section>
    );
  }

  if (skills.length === 0) {
    return (
      <section className="nrp-page nrp-stack">
        <h1>Practice</h1>
        <Alert tone="info" title="Add a skill first">
          Add the skills you want to work on to your profile, then pick one
          here.
        </Alert>
      </section>
    );
  }

  return (
    <section className="nrp-page nrp-stack">
      <h1>Practice</h1>
      <p className="nrp-text-muted">
        A short, single-skill run. It is scored like any other attempt and
        counts towards your progress, so there is no penalty for using it
        often.
      </p>

      {start.error ? <Alert tone="error">{errorMessage(start.error)}</Alert> : null}

      <form
        className="nrp-card nrp-stack"
        onSubmit={(event) => {
          event.preventDefault();
          start.mutate();
        }}
      >
        <div className="nrp-field">
          <label htmlFor="practice-skill">Skill</label>
          <select
            id="practice-skill"
            className="nrp-select"
            value={skillId}
            onChange={(event) => setSkillId(event.target.value)}
            required
          >
            <option value="">Choose a skill</option>
            {skills.map((skill) => (
              <option key={skill.skillId} value={skill.skillId}>
                {skill.skillName}
                {skill.focus ? ' (focus)' : ''}
              </option>
            ))}
          </select>
        </div>

        <fieldset className="nrp-field">
          <legend>What would you like to practise?</legend>
          {SECTIONS.map((option) => (
            <label key={option.value} className="nrp-choice">
              <input
                type="radio"
                name="practice-section"
                value={option.value}
                checked={section === option.value}
                onChange={() => setSection(option.value)}
              />
              <span>
                {option.label}
                <span className="nrp-text-muted nrp-text-small"> — {option.hint}</span>
              </span>
            </label>
          ))}
        </fieldset>

        <div className="nrp-field">
          <label htmlFor="practice-duration">Time budget</label>
          <select
            id="practice-duration"
            className="nrp-select"
            value={durationMinutes}
            onChange={(event) => setDurationMinutes(Number(event.target.value))}
          >
            {DURATIONS.map((minutes) => (
              <option key={minutes} value={minutes}>
                {minutes} minutes
              </option>
            ))}
          </select>
        </div>

        <div className="nrp-actions">
          <button
            type="submit"
            className="nrp-button"
            disabled={start.isPending || skillId === ''}
          >
            {start.isPending ? 'Preparing…' : 'Start practising'}
          </button>
        </div>
      </form>
    </section>
  );
}
