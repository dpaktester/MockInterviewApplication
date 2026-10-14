import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import JobDescriptionPage from '../pages/JobDescriptionPage';
import PracticePage from '../pages/PracticePage';
import QuestionBankPage from '../pages/QuestionBankPage';
import ResumePage from '../pages/ResumePage';
import SkillBrowserPage from '../pages/SkillBrowserPage';
import * as assessmentService from '../services/assessmentService';
import * as candidateService from '../services/candidateService';
import * as catalogService from '../services/catalogService';
import * as documentService from '../services/documentService';
import * as questionService from '../services/questionService';
import type {
  CandidateProfile,
  JobDescription,
  Page,
  Question,
  Resume,
  Skill,
} from '../types/api';
import { renderWithProviders, withRoles } from './testUtils';

vi.mock('../services/documentService');
vi.mock('../services/catalogService');
vi.mock('../services/questionService');
vi.mock('../services/candidateService');
vi.mock('../services/assessmentService');

const CANDIDATE = withRoles('ROLE_CANDIDATE');
const SKILL_ID = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa';
const ROLE_ID = 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb';

function page<T>(content: T[]): Page<T> {
  return {
    content,
    page: 0,
    size: 10,
    totalElements: content.length,
    totalPages: 1,
    first: true,
    last: true,
  };
}

function skill(): Skill {
  return {
    id: SKILL_ID,
    code: 'JAVA',
    name: 'Java',
    description: 'The JVM language.',
    categoryId: 'cccccccc-cccc-cccc-cccc-cccccccccccc',
    categoryCode: 'LANG',
    categoryName: 'Languages',
    targetQuestionCount: 40,
    displayOrder: 1,
    aliases: ['jdk'],
    active: true,
  };
}

describe('ResumePage', () => {
  const resume: Resume = {
    id: 'dddddddd-dddd-dddd-dddd-dddddddddddd',
    originalFilename: 'asha-rao.pdf',
    contentType: 'application/pdf',
    sizeBytes: 12000,
    parseStatus: 'COMPLETED',
    parseError: null,
    detectedExperienceMonths: 42,
    parsedAt: '2024-05-01T09:00:00Z',
    uploadedAt: '2024-05-01T09:00:00Z',
    extractedText: null,
    skills: null,
  };

  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(documentService.listResumes).mockResolvedValue([resume]);
    vi.mocked(documentService.getResume).mockResolvedValue({
      ...resume,
      extractedText: 'Senior engineer…',
      skills: [
        {
          id: 'eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee',
          skillId: SKILL_ID,
          skillName: 'Java',
          rawLabel: 'Java 17',
          confidence: '0.91',
          evidenceSnippet: 'Built services in Java 17',
          confirmed: false,
          rejected: false,
        },
      ],
    });
  });

  it('shows the detected experience in years and months', async () => {
    renderWithProviders(<ResumePage />, { route: '/resume', user: CANDIDATE });
    expect(await screen.findByText('3y 6m')).toBeInTheDocument();
  });

  it('does not apply a parsed skill until it is confirmed', async () => {
    vi.mocked(documentService.confirmResumeSkills).mockResolvedValue(resume);

    renderWithProviders(<ResumePage />, { route: '/resume', user: CANDIDATE });

    await userEvent.click(await screen.findByRole('button', { name: 'Review' }));
    const save = await screen.findByRole('button', {
      name: 'Save these decisions',
    });
    // Nothing has been decided yet, so there is nothing to save.
    expect(save).toBeDisabled();

    await userEvent.click(screen.getByLabelText('Add to my profile'));
    expect(save).toBeEnabled();
    await userEvent.click(save);

    expect(documentService.confirmResumeSkills).toHaveBeenCalledWith(
      resume.id,
      {
        confirmedIds: ['eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee'],
        rejectedIds: [],
      },
    );
  });

  it('shows the evidence snippet behind each proposal', async () => {
    renderWithProviders(<ResumePage />, { route: '/resume', user: CANDIDATE });
    await userEvent.click(await screen.findByRole('button', { name: 'Review' }));
    expect(
      await screen.findByText('“Built services in Java 17”'),
    ).toBeInTheDocument();
  });
});

describe('JobDescriptionPage', () => {
  const jd: JobDescription = {
    id: 'ffffffff-ffff-ffff-ffff-ffffffffffff',
    title: 'Backend Engineer',
    company: 'Acme',
    sourceType: 'TEXT',
    parseStatus: 'COMPLETED',
    parseError: null,
    jobRoleId: ROLE_ID,
    jobRoleTitle: 'Backend Engineer',
    minExperienceMonths: 36,
    maxExperienceMonths: 96,
    shared: false,
    owned: true,
    createdAt: '2024-05-01T09:00:00Z',
    rawText: null,
    skills: null,
  };

  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(documentService.listJobDescriptions).mockResolvedValue(page([jd]));
  });

  it('posts the pasted text', async () => {
    vi.mocked(documentService.createJobDescription).mockResolvedValue(jd);
    vi.mocked(documentService.getJobDescription).mockResolvedValue({
      ...jd,
      rawText: 'We are hiring…',
      skills: [],
    });

    renderWithProviders(<JobDescriptionPage />, {
      route: '/job-descriptions',
      user: CANDIDATE,
    });

    await userEvent.type(screen.getByLabelText('Title'), 'Platform Engineer');
    await userEvent.type(
      screen.getByLabelText('Description text'),
      'Kubernetes and Go',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Save and parse' }));

    expect(documentService.createJobDescription).toHaveBeenCalledWith({
      title: 'Platform Engineer',
      rawText: 'Kubernetes and Go',
    });
  });

  it('only offers delete on a description you own', async () => {
    vi.mocked(documentService.listJobDescriptions).mockResolvedValue(
      page([{ ...jd, owned: false }]),
    );

    renderWithProviders(<JobDescriptionPage />, {
      route: '/job-descriptions',
      user: CANDIDATE,
    });

    await screen.findByText('Backend Engineer');
    expect(screen.queryByRole('button', { name: 'Delete' })).toBeNull();
  });
});

describe('SkillBrowserPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(catalogService.listSkillCategories).mockResolvedValue([
      {
        id: 'cccccccc-cccc-cccc-cccc-cccccccccccc',
        code: 'LANG',
        name: 'Languages',
        description: null,
        displayOrder: 1,
        active: true,
      },
    ]);
    vi.mocked(catalogService.searchSkills).mockResolvedValue(page([skill()]));
    vi.mocked(catalogService.searchTechnologies).mockResolvedValue(
      page([
        {
          id: '99999999-9999-9999-9999-999999999999',
          code: 'SPRING',
          name: 'Spring Boot',
          description: 'Application framework',
          skillId: SKILL_ID,
          skillCode: 'JAVA',
          skillName: 'Java',
          vendor: null,
          active: true,
        },
      ]),
    );
  });

  it('reveals the technologies mapped to a skill on demand', async () => {
    renderWithProviders(<SkillBrowserPage />, { route: '/skills', user: CANDIDATE });

    await userEvent.click(
      await screen.findByRole('button', { name: 'Technologies' }),
    );
    expect(await screen.findByText('Spring Boot')).toBeInTheDocument();
    expect(catalogService.searchTechnologies).toHaveBeenCalledWith({
      skillId: SKILL_ID,
      size: 50,
    });
  });
});

describe('QuestionBankPage', () => {
  function question(overrides: Partial<Question> = {}): Question {
    return {
      id: '12121212-1212-1212-1212-121212121212',
      publicRef: 'Q-0500',
      questionText: 'Explain the JVM memory model.',
      questionType: 'SHORT_ANSWER',
      primarySkillId: SKILL_ID,
      primarySkillCode: 'JAVA',
      primarySkillName: 'Java',
      jobFamilyId: null,
      jobFamilyName: null,
      topic: null,
      subtopic: null,
      minExperienceMonths: 0,
      maxExperienceMonths: null,
      seniorityBand: null,
      difficulty: 'MEDIUM',
      expectedAnswer: null,
      rubricJson: null,
      explanation: null,
      maxScore: '1.00',
      weight: '1.00',
      estimatedTimeSeconds: 120,
      source: null,
      authorUserId: null,
      authorName: null,
      reviewStatus: 'DRAFT',
      rejectionReason: null,
      approvedAt: null,
      version: 1,
      active: true,
      archivedAt: null,
      aiGenerated: false,
      importBatchId: null,
      options: [],
      tags: [],
      prerequisites: [],
      secondarySkillIds: [],
      createdAt: '2024-05-01T09:00:00Z',
      updatedAt: '2024-05-01T09:00:00Z',
      ...overrides,
    };
  }

  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(catalogService.searchSkills).mockResolvedValue(page([skill()]));
    vi.mocked(questionService.listMyQuestions).mockResolvedValue(
      page([question()]),
    );
  });

  it('requires a correct option before a multiple-choice draft can be saved', async () => {
    renderWithProviders(<QuestionBankPage />, {
      route: '/questions',
      user: CANDIDATE,
    });

    await userEvent.type(
      screen.getByLabelText('Question'),
      'Which of these are JVM languages?',
    );
    await userEvent.selectOptions(await screen.findByLabelText('Skill'), SKILL_ID);
    await userEvent.type(screen.getByLabelText('Option A'), 'Kotlin');
    await userEvent.type(screen.getByLabelText('Option B'), 'Rust');

    const save = screen.getByRole('button', { name: 'Save as draft' });
    expect(save).toBeDisabled();

    await userEvent.click(screen.getAllByLabelText('Correct')[0]!);
    expect(save).toBeEnabled();
  });

  it('offers resubmission on a rejected question', async () => {
    vi.mocked(questionService.listMyQuestions).mockResolvedValue(
      page([
        question({
          reviewStatus: 'REJECTED',
          rejectionReason: 'Two options are both correct.',
        }),
      ]),
    );
    vi.mocked(questionService.submitForReview).mockResolvedValue(question());

    renderWithProviders(<QuestionBankPage />, {
      route: '/questions',
      user: CANDIDATE,
    });

    expect(
      await screen.findByText('Two options are both correct.'),
    ).toBeInTheDocument();
    await userEvent.click(
      screen.getByRole('button', { name: 'Submit for review' }),
    );
    expect(questionService.submitForReview).toHaveBeenCalledWith(
      '12121212-1212-1212-1212-121212121212',
    );
  });

  it('does not offer resubmission once a question is approved', async () => {
    vi.mocked(questionService.listMyQuestions).mockResolvedValue(
      page([question({ reviewStatus: 'APPROVED' })]),
    );

    renderWithProviders(<QuestionBankPage />, {
      route: '/questions',
      user: CANDIDATE,
    });

    await screen.findByText('APPROVED');
    expect(screen.queryByRole('button', { name: 'Submit for review' })).toBeNull();
  });
});

describe('PracticePage', () => {
  const profile: CandidateProfile = {
    id: '13131313-1313-1313-1313-131313131313',
    userId: '14141414-1414-1414-1414-141414141414',
    email: 'asha@example.com',
    fullName: 'Asha Rao',
    headline: null,
    bio: null,
    targetJobRoleId: ROLE_ID,
    targetJobRoleTitle: 'Backend Engineer',
    experienceYears: 3,
    experienceMonths: 6,
    totalExperienceMonths: 42,
    targetSeniority: null,
    preferredLanguage: 'java',
    targetCompany: null,
    industry: null,
    location: null,
    phone: null,
    linkedinUrl: null,
    githubUrl: null,
    onboardingCompleted: true,
    skills: [
      {
        skillId: SKILL_ID,
        skillCode: 'JAVA',
        skillName: 'Java',
        categoryName: 'Languages',
        proficiency: 'ADVANCED',
        yearsExperience: 3,
        selfRating: 4,
        focus: true,
      },
    ],
  };

  beforeEach(() => vi.resetAllMocks());

  it('asks for a target role before offering practice', async () => {
    vi.mocked(candidateService.getMyProfile).mockResolvedValue({
      ...profile,
      targetJobRoleId: null,
    });

    renderWithProviders(<PracticePage />, { route: '/practice', user: CANDIDATE });

    expect(
      await screen.findByText('Choose a target role first'),
    ).toBeInTheDocument();
  });

  it('creates a PRACTICE session and starts it', async () => {
    vi.mocked(candidateService.getMyProfile).mockResolvedValue(profile);
    const session = { id: '15151515-1515-1515-1515-151515151515' };
    vi.mocked(assessmentService.createSession).mockResolvedValue(
      session as never,
    );
    vi.mocked(assessmentService.startSession).mockResolvedValue(session as never);

    renderWithProviders(<PracticePage />, { route: '/practice', user: CANDIDATE });

    await userEvent.selectOptions(await screen.findByLabelText('Skill'), SKILL_ID);
    await userEvent.click(screen.getByRole('button', { name: 'Start practising' }));

    expect(assessmentService.createSession).toHaveBeenCalledWith(
      expect.objectContaining({
        mode: 'PRACTICE',
        skillIds: [SKILL_ID],
        sectionTypes: ['OBJECTIVE'],
        jobRoleId: ROLE_ID,
      }),
    );
    expect(assessmentService.startSession).toHaveBeenCalledWith(session.id);
  });
});
