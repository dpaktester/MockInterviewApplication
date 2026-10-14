import { useEffect, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import SkillSelector from '../components/SkillSelector';
import Spinner from '../components/Spinner';
import { useJobFamilies, useJobRoles } from '../hooks/useCatalog';
import {
  getMyProfile,
  getMyProgress,
  replaceMyProfile,
} from '../services/candidateService';
import { errorMessage, fieldErrors } from '../utils/errors';
import type {
  CandidateProfile,
  CandidateProfileInput,
  CandidateSkillInput,
} from '../types/api';

function toInput(profile: CandidateProfile): CandidateProfileInput {
  return {
    headline: profile.headline ?? '',
    bio: profile.bio ?? '',
    targetJobRoleId: profile.targetJobRoleId ?? null,
    experienceYears: profile.experienceYears,
    experienceMonths: profile.experienceMonths,
    targetSeniority: profile.targetSeniority ?? '',
    preferredLanguage: profile.preferredLanguage ?? '',
    targetCompany: profile.targetCompany ?? '',
    industry: profile.industry ?? '',
    location: profile.location ?? '',
    phone: profile.phone ?? '',
    linkedinUrl: profile.linkedinUrl ?? '',
    githubUrl: profile.githubUrl ?? '',
    onboardingCompleted: profile.onboardingCompleted,
    skills: profile.skills.map((skill) => ({
      skillId: skill.skillId,
      proficiency: skill.proficiency,
      yearsExperience:
        skill.yearsExperience === null || skill.yearsExperience === undefined
          ? null
          : Number(skill.yearsExperience),
      selfRating: skill.selfRating ?? null,
      focus: skill.focus,
    })),
  };
}

export default function ProfilePage() {
  const queryClient = useQueryClient();
  const profileQuery = useQuery({
    queryKey: ['candidate', 'profile'],
    queryFn: getMyProfile,
  });
  const progressQuery = useQuery({
    queryKey: ['candidate', 'progress'],
    queryFn: getMyProgress,
  });

  const [form, setForm] = useState<CandidateProfileInput | null>(null);
  const [saved, setSaved] = useState(false);

  // The server response is the source of truth; local edits start from it and
  // are discarded whenever it is refetched.
  useEffect(() => {
    if (profileQuery.data) {
      setForm(toInput(profileQuery.data));
    }
  }, [profileQuery.data]);

  const families = useJobFamilies();
  const [familyId, setFamilyId] = useState('');
  const roles = useJobRoles(familyId || undefined);

  const save = useMutation({
    mutationFn: (input: CandidateProfileInput) => replaceMyProfile(input),
    onSuccess: async (updated) => {
      setSaved(true);
      queryClient.setQueryData(['candidate', 'profile'], updated);
      await queryClient.invalidateQueries({ queryKey: ['candidate', 'progress'] });
    },
  });

  if (profileQuery.isLoading || form === null) {
    return <Spinner label="Loading your profile…" />;
  }

  if (profileQuery.isError) {
    return (
      <Alert tone="error" title="Could not load your profile">
        {errorMessage(profileQuery.error)}
      </Alert>
    );
  }

  const fields = fieldErrors(save.error);
  const patch = (next: Partial<CandidateProfileInput>) => {
    setSaved(false);
    setForm((current) => (current ? { ...current, ...next } : current));
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    // Submitting the form is what completes onboarding; there is no separate
    // "finish" button to forget to press.
    save.mutate({ ...form, onboardingCompleted: true });
  };

  const progress = progressQuery.data;

  return (
    <div className="nrp-stack">
      <header>
        <h1>Your profile</h1>
        <p className="nrp-text-muted">
          The selection engine matches questions to your target role, your exact
          experience and the skills you declare here.
        </p>
      </header>

      {progress ? (
        <section className="nrp-card" aria-label="Profile completeness">
          <h2>Readiness</h2>
          <p>
            Profile {progress.profileCompletionPercent}% complete ·{' '}
            {progress.declaredSkillCount} skills declared ·{' '}
            {progress.requirementsMet} of {progress.requiredSkillCount} role
            requirements met.
          </p>
          {progress.gaps.filter((gap) => !gap.met).length > 0 ? (
            <p>
              Gaps:{' '}
              {progress.gaps
                .filter((gap) => !gap.met)
                .map((gap) => gap.skillName)
                .join(', ')}
            </p>
          ) : null}
        </section>
      ) : null}

      {saved ? <Alert tone="success">Your profile has been saved.</Alert> : null}
      {save.isError ? (
        <Alert tone="error" title="Could not save your profile">
          {errorMessage(save.error)}
        </Alert>
      ) : null}

      <form className="nrp-stack" onSubmit={handleSubmit} noValidate>
        <fieldset className="nrp-fieldset">
          <legend>About you</legend>
          <div className="nrp-field">
            <label className="nrp-field__label" htmlFor="profile-headline">
              Headline
            </label>
            <input
              id="profile-headline"
              className="nrp-input"
              maxLength={200}
              value={form.headline ?? ''}
              onChange={(event) => patch({ headline: event.target.value })}
            />
            {fields.headline ? (
              <p className="nrp-field__error">{fields.headline}</p>
            ) : null}
          </div>
          <div className="nrp-field">
            <label className="nrp-field__label" htmlFor="profile-bio">
              Summary
            </label>
            <textarea
              id="profile-bio"
              className="nrp-textarea"
              rows={4}
              maxLength={2000}
              value={form.bio ?? ''}
              onChange={(event) => patch({ bio: event.target.value })}
            />
          </div>
        </fieldset>

        <fieldset className="nrp-fieldset">
          <legend>Target role and experience</legend>
          <div className="nrp-row">
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-family">
                Job family
              </label>
              <select
                id="profile-family"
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
              <label className="nrp-field__label" htmlFor="profile-role">
                Target role
              </label>
              <select
                id="profile-role"
                className="nrp-select"
                value={form.targetJobRoleId ?? ''}
                onChange={(event) =>
                  patch({ targetJobRoleId: event.target.value || null })
                }
              >
                <option value="">Not decided yet</option>
                {(roles.data?.content ?? []).map((role) => (
                  <option key={role.id} value={role.id}>
                    {role.title}
                  </option>
                ))}
              </select>
              {fields.targetJobRoleId ? (
                <p className="nrp-field__error">{fields.targetJobRoleId}</p>
              ) : null}
            </div>
          </div>
          <div className="nrp-row">
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-years">
                Years of experience
              </label>
              <input
                id="profile-years"
                className="nrp-input nrp-input--compact"
                type="number"
                min={0}
                max={60}
                required
                value={form.experienceYears}
                onChange={(event) =>
                  patch({ experienceYears: Number(event.target.value) })
                }
              />
              {fields.experienceYears ? (
                <p className="nrp-field__error">{fields.experienceYears}</p>
              ) : null}
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-months">
                Additional months
              </label>
              <input
                id="profile-months"
                className="nrp-input nrp-input--compact"
                type="number"
                min={0}
                max={11}
                required
                value={form.experienceMonths}
                onChange={(event) =>
                  patch({ experienceMonths: Number(event.target.value) })
                }
              />
              {fields.experienceMonths ? (
                <p className="nrp-field__error">{fields.experienceMonths}</p>
              ) : null}
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-seniority">
                Target seniority
              </label>
              <input
                id="profile-seniority"
                className="nrp-input"
                maxLength={120}
                value={form.targetSeniority ?? ''}
                onChange={(event) => patch({ targetSeniority: event.target.value })}
              />
            </div>
          </div>
        </fieldset>

        <SkillSelector
          value={form.skills}
          onChange={(skills: CandidateSkillInput[]) => patch({ skills })}
        />

        <fieldset className="nrp-fieldset">
          <legend>Contact and context</legend>
          <div className="nrp-row">
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-company">
                Target company
              </label>
              <input
                id="profile-company"
                className="nrp-input"
                maxLength={150}
                value={form.targetCompany ?? ''}
                onChange={(event) => patch({ targetCompany: event.target.value })}
              />
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-industry">
                Industry
              </label>
              <input
                id="profile-industry"
                className="nrp-input"
                maxLength={150}
                value={form.industry ?? ''}
                onChange={(event) => patch({ industry: event.target.value })}
              />
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-location">
                Location
              </label>
              <input
                id="profile-location"
                className="nrp-input"
                maxLength={150}
                value={form.location ?? ''}
                onChange={(event) => patch({ location: event.target.value })}
              />
            </div>
          </div>
          <div className="nrp-row">
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-linkedin">
                LinkedIn URL
              </label>
              <input
                id="profile-linkedin"
                className="nrp-input"
                type="url"
                maxLength={300}
                value={form.linkedinUrl ?? ''}
                onChange={(event) => patch({ linkedinUrl: event.target.value })}
              />
              {fields.linkedinUrl ? (
                <p className="nrp-field__error">{fields.linkedinUrl}</p>
              ) : null}
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-github">
                GitHub URL
              </label>
              <input
                id="profile-github"
                className="nrp-input"
                type="url"
                maxLength={300}
                value={form.githubUrl ?? ''}
                onChange={(event) => patch({ githubUrl: event.target.value })}
              />
              {fields.githubUrl ? (
                <p className="nrp-field__error">{fields.githubUrl}</p>
              ) : null}
            </div>
            <div className="nrp-field">
              <label className="nrp-field__label" htmlFor="profile-phone">
                Phone
              </label>
              <input
                id="profile-phone"
                className="nrp-input"
                maxLength={40}
                value={form.phone ?? ''}
                onChange={(event) => patch({ phone: event.target.value })}
              />
              {fields.phone ? (
                <p className="nrp-field__error">{fields.phone}</p>
              ) : null}
            </div>
          </div>
        </fieldset>

        <div className="nrp-actions">
          <button className="nrp-button" type="submit" disabled={save.isPending}>
            {save.isPending ? 'Saving…' : 'Save profile'}
          </button>
        </div>
      </form>
    </div>
  );
}
