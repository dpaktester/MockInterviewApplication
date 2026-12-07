import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { useJobFamilies, useJobRoles } from '../hooks/useCatalog';
import { getMyProfile } from '../services/candidateService';
import { listRoleSkillRequirements } from '../services/catalogService';
import { createSession } from '../services/assessmentService';
import { errorMessage, fieldErrors } from '../utils/errors';
import type {
  DifficultyPreference,
  InterviewConfigInput,
  SectionType,
  SessionMode,
} from '../types/api';

const DURATIONS = [15, 30, 45, 60, 90, 120];
const MAX_SKILLS = 20;

const SECTION_LABELS: Record<SectionType, string> = {
  OBJECTIVE: 'Objective — multiple choice, short answer and written questions',
  CODING: 'Coding — challenges solved in the in-browser editor',
  BEHAVIORAL: 'Behavioural — scenario questions marked against a rubric',
};

const DIFFICULTY_LABELS: Record<DifficultyPreference, string> = {
  EASY: 'Gentle — weighted toward easier questions',
  BALANCED: 'Balanced — the standard mix for your experience',
  HARD: 'Demanding — weighted toward harder questions',
  ADAPTIVE: 'Adaptive — difficulty follows how you are doing',
};

type Step = 0 | 1 | 2 | 3;

const STEP_TITLES = [
  'Target role',
  'Skills to practise',
  'Format and duration',
  'Review and start',
];

/**
 * The interview setup wizard.
 *
 * It is a wizard rather than one long form because the later steps depend on
 * the earlier ones: the skill list is derived from the chosen role, and the
 * section choices change what the duration buys you. Everything is held in
 * one config object and posted once, because the backend creates the session
 * and selects the questions in a single call.
 */
export default function InterviewSetupPage() {
  const navigate = useNavigate();
  const [step, setStep] = useState<Step>(0);

  const profile = useQuery({ queryKey: ['candidate', 'profile'], queryFn: getMyProfile });

  const [familyId, setFamilyId] = useState('');
  const families = useJobFamilies();
  const roles = useJobRoles(familyId || undefined);

  const [config, setConfig] = useState<InterviewConfigInput>({
    jobRoleId: '',
    experienceYears: 0,
    experienceMonths: 0,
    skillIds: [],
    durationMinutes: 45,
    sectionTypes: ['OBJECTIVE'],
    difficultyPreference: 'BALANCED',
    mode: 'FULL_INTERVIEW',
    focusTopics: [],
  });

  // Seed from the saved profile so a candidate who filled it in does not
  // retype their role and experience. Only once, and only into empty fields.
  useEffect(() => {
    if (!profile.data) {
      return;
    }
    setConfig((current) =>
      current.jobRoleId
        ? current
        : {
            ...current,
            jobRoleId: profile.data.targetJobRoleId ?? '',
            experienceYears: profile.data.experienceYears,
            experienceMonths: profile.data.experienceMonths,
            skillIds: profile.data.skills
              .filter((skill) => skill.focus)
              .slice(0, MAX_SKILLS)
              .map((skill) => skill.skillId),
            targetCompany: profile.data.targetCompany ?? undefined,
            targetSeniority: profile.data.targetSeniority ?? undefined,
            preferredLanguage: profile.data.preferredLanguage ?? undefined,
          },
    );
  }, [profile.data]);

  const requirements = useQuery({
    queryKey: ['catalog', 'role-skills', config.jobRoleId],
    queryFn: () => listRoleSkillRequirements(config.jobRoleId),
    enabled: config.jobRoleId !== '',
  });

  /**
   * The skills on offer are the role's requirements plus anything the
   * candidate declared, de-duplicated. Offering the whole 219-skill catalog
   * here would bury the handful that matter for the chosen role.
   */
  const skillChoices = useMemo(() => {
    const byId = new Map<string, string>();
    for (const requirement of requirements.data ?? []) {
      byId.set(requirement.skillId, requirement.skillName);
    }
    for (const declared of profile.data?.skills ?? []) {
      byId.set(declared.skillId, declared.skillName);
    }
    return [...byId.entries()]
      .map(([id, name]) => ({ id, name }))
      .sort((left, right) => left.name.localeCompare(right.name));
  }, [requirements.data, profile.data]);

  const create = useMutation({
    mutationFn: (input: InterviewConfigInput) => createSession(input),
    onSuccess: (session) => navigate(`/interviews/${session.id}`),
  });

  const fields = fieldErrors(create.error);
  const patch = (next: Partial<InterviewConfigInput>) =>
    setConfig((current) => ({ ...current, ...next }));

  const toggleSkill = (skillId: string) => {
    setConfig((current) => {
      const selected = current.skillIds.includes(skillId);
      if (!selected && current.skillIds.length >= MAX_SKILLS) {
        return current;
      }
      return {
        ...current,
        skillIds: selected
          ? current.skillIds.filter((id) => id !== skillId)
          : [...current.skillIds, skillId],
      };
    });
  };

  const toggleSection = (sectionType: SectionType) => {
    setConfig((current) => {
      const selected = current.sectionTypes.includes(sectionType);
      // At least one section must remain: the backend rejects an empty list,
      // and clearing the last checkbox would be a dead end for the user.
      if (selected && current.sectionTypes.length === 1) {
        return current;
      }
      return {
        ...current,
        sectionTypes: selected
          ? current.sectionTypes.filter((type) => type !== sectionType)
          : [...current.sectionTypes, sectionType],
      };
    });
  };

  const stepValid: Record<Step, boolean> = {
    0: config.jobRoleId !== '',
    1: config.skillIds.length > 0,
    2: config.sectionTypes.length > 0 && config.durationMinutes >= 5,
    3: true,
  };

  const selectedRole = (roles.data?.content ?? []).find(
    (role) => role.id === config.jobRoleId,
  );

  if (profile.isLoading) {
    return <Spinner label="Loading your profile…" />;
  }

  return (
    <div className="nrp-stack">
      <header>
        <h1>Start a mock interview</h1>
        <p className="nrp-text-muted">
          Step {step + 1} of 4: {STEP_TITLES[step]}
        </p>
      </header>

      <ol className="nrp-steps" aria-label="Setup progress">
        {STEP_TITLES.map((title, index) => (
          <li
            key={title}
            className={
              index === step
                ? 'nrp-steps__item nrp-steps__item--current'
                : 'nrp-steps__item'
            }
            aria-current={index === step ? 'step' : undefined}
          >
            {title}
          </li>
        ))}
      </ol>

      {create.isError ? (
        <Alert tone="error" title="Could not create the interview">
          {errorMessage(create.error)}
        </Alert>
      ) : null}

      {step === 0 ? (
        <fieldset className="nrp-fieldset">
          <legend>Which role are you preparing for?</legend>
          <div className="nrp-row">
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="wizard-family">
                Job family
              </label>
              <select
                id="wizard-family"
                className="nrp-select"
                value={familyId}
                onChange={(event) => setFamilyId(event.target.value)}
              >
                <option value="">All families</option>
                {(families.data ?? []).map((family) => (
                  <option key={family.id} value={family.id}>
                    {family.name}
                  </option>
                ))}
              </select>
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="wizard-role">
                Role
              </label>
              <select
                id="wizard-role"
                className="nrp-select"
                required
                value={config.jobRoleId}
                onChange={(event) => patch({ jobRoleId: event.target.value })}
              >
                <option value="">Choose a role…</option>
                {(roles.data?.content ?? []).map((role) => (
                  <option key={role.id} value={role.id}>
                    {role.title}
                  </option>
                ))}
              </select>
              {fields.jobRoleId ? (
                <p className="nrp-field__error">{fields.jobRoleId}</p>
              ) : null}
            </div>
          </div>
          <div className="nrp-row">
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="wizard-years">
                Years of experience
              </label>
              <input
                id="wizard-years"
                className="nrp-input nrp-input--compact"
                type="number"
                min={0}
                max={60}
                value={config.experienceYears}
                onChange={(event) =>
                  patch({ experienceYears: Number(event.target.value) })
                }
              />
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="wizard-months">
                Additional months
              </label>
              <input
                id="wizard-months"
                className="nrp-input nrp-input--compact"
                type="number"
                min={0}
                max={11}
                value={config.experienceMonths}
                onChange={(event) =>
                  patch({ experienceMonths: Number(event.target.value) })
                }
              />
            </div>
          </div>
          <p className="nrp-field__hint">
            Questions are filtered to an experience window around this figure,
            so an honest number produces a more useful interview.
          </p>
        </fieldset>
      ) : null}

      {step === 1 ? (
        <fieldset className="nrp-fieldset">
          <legend>What should the interview cover?</legend>
          {requirements.isLoading ? <Spinner label="Loading role skills…" /> : null}
          {skillChoices.length === 0 && !requirements.isLoading ? (
            <Alert tone="warning">
              This role has no catalogued skills and your profile declares
              none. Add skills to your profile first.
            </Alert>
          ) : null}
          <ul className="nrp-checklist">
            {skillChoices.map((skill) => (
              <li key={skill.id}>
                <label>
                  <input
                    type="checkbox"
                    checked={config.skillIds.includes(skill.id)}
                    onChange={() => toggleSkill(skill.id)}
                  />{' '}
                  {skill.name}
                </label>
              </li>
            ))}
          </ul>
          <p className="nrp-field__hint">
            {config.skillIds.length} of at most {MAX_SKILLS} selected.
          </p>
          {fields.skillIds ? (
            <p className="nrp-field__error">{fields.skillIds}</p>
          ) : null}
        </fieldset>
      ) : null}

      {step === 2 ? (
        <fieldset className="nrp-fieldset">
          <legend>Format</legend>
          <div className="nrp-field">
            <span className="nrp-field__label" id="wizard-sections-label">
              Sections
            </span>
            <ul className="nrp-checklist" aria-labelledby="wizard-sections-label">
              {(Object.keys(SECTION_LABELS) as SectionType[]).map((sectionType) => (
                <li key={sectionType}>
                  <label>
                    <input
                      type="checkbox"
                      checked={config.sectionTypes.includes(sectionType)}
                      onChange={() => toggleSection(sectionType)}
                    />{' '}
                    {SECTION_LABELS[sectionType]}
                  </label>
                </li>
              ))}
            </ul>
            {fields.sectionTypes ? (
              <p className="nrp-field__error">{fields.sectionTypes}</p>
            ) : null}
          </div>
          <div className="nrp-row">
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="wizard-duration">
                Duration
              </label>
              <select
                id="wizard-duration"
                className="nrp-select"
                value={config.durationMinutes}
                onChange={(event) =>
                  patch({ durationMinutes: Number(event.target.value) })
                }
              >
                {DURATIONS.map((minutes) => (
                  <option key={minutes} value={minutes}>
                    {minutes} minutes
                  </option>
                ))}
              </select>
              {fields.durationMinutes ? (
                <p className="nrp-field__error">{fields.durationMinutes}</p>
              ) : null}
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="wizard-difficulty">
                Difficulty
              </label>
              <select
                id="wizard-difficulty"
                className="nrp-select"
                value={config.difficultyPreference}
                onChange={(event) =>
                  patch({
                    difficultyPreference: event.target
                      .value as DifficultyPreference,
                  })
                }
              >
                {(
                  Object.keys(DIFFICULTY_LABELS) as DifficultyPreference[]
                ).map((preference) => (
                  <option key={preference} value={preference}>
                    {DIFFICULTY_LABELS[preference]}
                  </option>
                ))}
              </select>
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="wizard-mode">
                Mode
              </label>
              <select
                id="wizard-mode"
                className="nrp-select"
                value={config.mode}
                onChange={(event) =>
                  patch({ mode: event.target.value as SessionMode })
                }
              >
                <option value="FULL_INTERVIEW">
                  Full interview — timed, scored at the end
                </option>
                <option value="PRACTICE">
                  Practice — the same questions, no pressure
                </option>
              </select>
            </div>
          </div>
          <p className="nrp-field__hint">
            The number of questions is derived from the time budget, so a
            longer interview means more questions rather than longer ones.
          </p>
        </fieldset>
      ) : null}

      {step === 3 ? (
        <section className="nrp-card nrp-stack" aria-label="Summary">
          <h2>Ready to start</h2>
          <dl className="nrp-summary">
            <dt>Role</dt>
            <dd>{selectedRole?.title ?? 'Selected role'}</dd>
            <dt>Experience</dt>
            <dd>
              {config.experienceYears} years {config.experienceMonths} months
            </dd>
            <dt>Skills</dt>
            <dd>
              {config.skillIds
                .map(
                  (id) =>
                    skillChoices.find((skill) => skill.id === id)?.name ?? id,
                )
                .join(', ')}
            </dd>
            <dt>Sections</dt>
            <dd>{config.sectionTypes.join(', ')}</dd>
            <dt>Duration</dt>
            <dd>{config.durationMinutes} minutes</dd>
            <dt>Difficulty</dt>
            <dd>{config.difficultyPreference}</dd>
          </dl>
          <p className="nrp-field__hint">
            The clock starts when you open the interview, not now.
          </p>
        </section>
      ) : null}

      <div className="nrp-actions">
        {step > 0 ? (
          <button
            type="button"
            className="nrp-button nrp-button--secondary"
            onClick={() => setStep((current) => (current - 1) as Step)}
          >
            Back
          </button>
        ) : null}
        {step < 3 ? (
          <button
            type="button"
            className="nrp-button"
            disabled={!stepValid[step]}
            onClick={() => setStep((current) => (current + 1) as Step)}
          >
            Continue
          </button>
        ) : (
          <button
            type="button"
            className="nrp-button"
            disabled={create.isPending}
            onClick={() => create.mutate(config)}
          >
            {create.isPending ? 'Building your interview…' : 'Create interview'}
          </button>
        )}
      </div>
    </div>
  );
}
