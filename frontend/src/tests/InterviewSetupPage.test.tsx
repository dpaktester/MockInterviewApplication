import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import InterviewSetupPage from '../pages/InterviewSetupPage';
import { renderWithProviders } from './testUtils';
import * as candidateService from '../services/candidateService';
import * as catalogService from '../services/catalogService';
import * as assessmentService from '../services/assessmentService';
import type {
  CandidateProfile,
  JobFamily,
  JobRole,
  Page,
  RoleSkillRequirement,
  Session,
} from '../types/api';

vi.mock('../services/candidateService');
vi.mock('../services/catalogService');
vi.mock('../services/assessmentService');

const navigate = vi.fn();
vi.mock('react-router-dom', async () => {
  const actual = await vi.importActual<typeof import('react-router-dom')>(
    'react-router-dom',
  );
  return { ...actual, useNavigate: () => navigate };
});

const ROLE_ID = '11111111-1111-1111-1111-111111111111';
const SKILL_JAVA = '22222222-2222-2222-2222-222222222222';
const SKILL_SQL = '33333333-3333-3333-3333-333333333333';

function page<T>(content: T[]): Page<T> {
  return {
    content,
    page: 0,
    size: content.length,
    totalElements: content.length,
    totalPages: 1,
    first: true,
    last: true,
  };
}

const profile: CandidateProfile = {
  id: 'p1',
  userId: 'u1',
  email: 'candidate@nextroundprep.dev',
  fullName: 'Casey Candidate',
  headline: null,
  bio: null,
  targetJobRoleId: ROLE_ID,
  targetJobRoleTitle: 'Backend Engineer',
  experienceYears: 4,
  experienceMonths: 6,
  totalExperienceMonths: 54,
  targetSeniority: null,
  preferredLanguage: 'JAVA',
  targetCompany: null,
  industry: null,
  location: null,
  phone: null,
  linkedinUrl: null,
  githubUrl: null,
  onboardingCompleted: true,
  skills: [
    {
      skillId: SKILL_JAVA,
      skillCode: 'JAVA',
      skillName: 'Java',
      categoryName: 'Languages',
      proficiency: 'ADVANCED',
      yearsExperience: '4.0',
      selfRating: 4,
      focus: true,
    },
  ],
};

const roles: JobRole[] = [
  {
    id: ROLE_ID,
    jobFamilyId: 'f1',
    jobFamilyCode: 'ENG',
    jobFamilyName: 'Engineering',
    code: 'BACKEND_ENGINEER',
    title: 'Backend Engineer',
    description: null,
    displayOrder: 1,
    active: true,
  },
];

const families: JobFamily[] = [
  { id: 'f1', code: 'ENG', name: 'Engineering', displayOrder: 1, active: true },
];

const requirements: RoleSkillRequirement[] = [
  {
    id: 'r1',
    jobRoleId: ROLE_ID,
    skillId: SKILL_JAVA,
    skillCode: 'JAVA',
    skillName: 'Java',
    importance: 'CRITICAL',
    minProficiency: 'INTERMEDIATE',
    minExperienceMonths: 0,
  },
  {
    id: 'r2',
    jobRoleId: ROLE_ID,
    skillId: SKILL_SQL,
    skillCode: 'SQL',
    skillName: 'SQL',
    importance: 'IMPORTANT',
    minProficiency: 'INTERMEDIATE',
    minExperienceMonths: 0,
  },
];

describe('InterviewSetupPage', () => {
  beforeEach(() => {
    vi.mocked(candidateService.getMyProfile).mockResolvedValue(profile);
    vi.mocked(catalogService.listJobFamilies).mockResolvedValue(families);
    vi.mocked(catalogService.searchJobRoles).mockResolvedValue(page(roles));
    vi.mocked(catalogService.listRoleSkillRequirements).mockResolvedValue(
      requirements,
    );
    vi.mocked(assessmentService.createSession).mockResolvedValue({
      id: 'session-1',
    } as Session);
    navigate.mockClear();
  });

  it('prefills the target role and experience from the saved profile', async () => {
    renderWithProviders(<InterviewSetupPage />);
    const roleSelect = await screen.findByLabelText('Role');
    await waitFor(() => expect(roleSelect).toHaveValue(ROLE_ID));
    expect(screen.getByLabelText('Years of experience')).toHaveValue(4);
    expect(screen.getByLabelText('Additional months')).toHaveValue(6);
  });

  it('offers the role requirements and the declared skills, de-duplicated', async () => {
    const user = userEvent.setup();
    renderWithProviders(<InterviewSetupPage />);
    await screen.findByLabelText('Role');
    await user.click(screen.getByRole('button', { name: 'Continue' }));

    expect(await screen.findByLabelText('Java')).toBeInTheDocument();
    expect(screen.getByLabelText('SQL')).toBeInTheDocument();
    // Java is both a role requirement and a declared skill; it must appear once.
    expect(screen.getAllByLabelText('Java')).toHaveLength(1);
  });

  it('posts the whole configuration in one call and opens the session', async () => {
    const user = userEvent.setup();
    renderWithProviders(<InterviewSetupPage />);
    await screen.findByLabelText('Role');

    await user.click(screen.getByRole('button', { name: 'Continue' }));
    await screen.findByLabelText('SQL');
    await user.click(screen.getByLabelText('SQL'));
    await user.click(screen.getByRole('button', { name: 'Continue' }));

    await screen.findByLabelText('Duration');
    await user.selectOptions(screen.getByLabelText('Duration'), '60');
    await user.click(screen.getByRole('button', { name: 'Continue' }));

    await user.click(screen.getByRole('button', { name: 'Create interview' }));

    await waitFor(() =>
      expect(assessmentService.createSession).toHaveBeenCalledOnce(),
    );
    const sent = vi.mocked(assessmentService.createSession).mock.calls[0]![0];
    expect(sent.jobRoleId).toBe(ROLE_ID);
    expect(sent.durationMinutes).toBe(60);
    expect(sent.skillIds).toContain(SKILL_JAVA);
    expect(sent.skillIds).toContain(SKILL_SQL);
    expect(navigate).toHaveBeenCalledWith('/interviews/session-1');
  });

  it('refuses to clear the last remaining section', async () => {
    const user = userEvent.setup();
    renderWithProviders(<InterviewSetupPage />);
    await screen.findByLabelText('Role');
    await user.click(screen.getByRole('button', { name: 'Continue' }));
    await screen.findByLabelText('SQL');
    await user.click(screen.getByRole('button', { name: 'Continue' }));

    const objective = await screen.findByRole('checkbox', { name: /^Objective/ });
    expect(objective).toBeChecked();
    await user.click(objective);
    // The backend rejects an empty section list, so unchecking the last one
    // has to be a no-op rather than a dead end.
    expect(objective).toBeChecked();
  });
});
