import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import AdminAuditPage from '../pages/AdminAuditPage';
import AdminCoveragePage from '../pages/AdminCoveragePage';
import AdminDashboardPage from '../pages/AdminDashboardPage';
import AdminImportPage from '../pages/AdminImportPage';
import AdminQuestionBankPage from '../pages/AdminQuestionBankPage';
import AdminQuestionReviewPage from '../pages/AdminQuestionReviewPage';
import AdminSettingsPage from '../pages/AdminSettingsPage';
import * as adminService from '../services/adminService';
import * as catalogService from '../services/catalogService';
import type { AuditEvent, Page, Question, Setting } from '../types/api';
import { renderWithProviders, withRoles } from './testUtils';

vi.mock('../services/adminService');
vi.mock('../services/catalogService');

const ADMIN = withRoles('ROLE_ADMIN');
const QUESTION_ID = '11111111-1111-1111-1111-111111111111';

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

function question(): Question {
  return {
    id: QUESTION_ID,
    publicRef: 'Q-0101',
    questionText: 'What does the volatile keyword guarantee?',
    questionType: 'SHORT_ANSWER',
    primarySkillId: '22222222-2222-2222-2222-222222222222',
    primarySkillCode: 'JAVA',
    primarySkillName: 'Java',
    jobFamilyId: null,
    jobFamilyName: null,
    topic: 'Concurrency',
    subtopic: null,
    minExperienceMonths: 0,
    maxExperienceMonths: null,
    seniorityBand: null,
    difficulty: 'MEDIUM',
    expectedAnswer: 'Visibility and ordering, not atomicity.',
    rubricJson: null,
    explanation: null,
    maxScore: '1.00',
    weight: '1.00',
    estimatedTimeSeconds: 120,
    source: null,
    authorUserId: '33333333-3333-3333-3333-333333333333',
    authorName: 'Asha Rao',
    reviewStatus: 'PENDING_REVIEW',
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
  };
}

describe('AdminDashboardPage', () => {
  beforeEach(() => vi.resetAllMocks());

  it('shows platform counters and the weakest coverage', async () => {
    vi.mocked(adminService.getStats).mockResolvedValue({
      totalUsers: 142,
      usersByRole: { ROLE_CANDIDATE: 128, ROLE_ADMIN: 3 },
      totalQuestions: 940,
      questionsByReviewStatus: { APPROVED: 812, PENDING_REVIEW: 96 },
      totalSessions: 611,
      sessionsByStatus: { SCORED: 488 },
      completedSessions: 488,
      totalCodeSubmissions: 1204,
      weakestCoverage: [
        { skillCode: 'CONC', skillName: 'Concurrency', approvedQuestions: 2 },
      ],
      auditEventsLast24h: 318,
    });

    renderWithProviders(<AdminDashboardPage />, { route: '/admin', user: ADMIN });

    expect(await screen.findByText('142')).toBeInTheDocument();
    expect(screen.getByText('Concurrency')).toBeInTheDocument();
    expect(screen.getByRole('row', { name: /ROLE_CANDIDATE/ })).toBeInTheDocument();
  });
});

describe('AdminQuestionReviewPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(adminService.listPendingQuestions).mockResolvedValue(
      page([question()]),
    );
  });

  it('will not reject without a reason but will approve without one', async () => {
    renderWithProviders(<AdminQuestionReviewPage />, {
      route: '/admin/questions/review',
      user: ADMIN,
    });

    await screen.findByText('Q-0101');
    expect(screen.getByRole('button', { name: 'Reject' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Approve' })).toBeEnabled();
  });

  it('sends the reviewer comment with a rejection', async () => {
    vi.mocked(adminService.rejectQuestion).mockResolvedValue(question());

    renderWithProviders(<AdminQuestionReviewPage />, {
      route: '/admin/questions/review',
      user: ADMIN,
    });

    await screen.findByText('Q-0101');
    await userEvent.type(
      screen.getByLabelText('Reviewer comment'),
      'Ambiguous wording',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Reject' }));

    expect(adminService.rejectQuestion).toHaveBeenCalledWith(
      QUESTION_ID,
      'Ambiguous wording',
    );
  });

  it('celebrates an empty queue rather than showing a blank list', async () => {
    vi.mocked(adminService.listPendingQuestions).mockResolvedValue(page([]));

    renderWithProviders(<AdminQuestionReviewPage />, {
      route: '/admin/questions/review',
      user: ADMIN,
    });

    expect(
      await screen.findByText('Nothing is waiting for review.'),
    ).toBeInTheDocument();
  });
});

describe('AdminSettingsPage', () => {
  const editable: Setting = {
    id: '44444444-4444-4444-4444-444444444444',
    key: 'assessment.default.question.count',
    value: '20',
    valueType: 'INTEGER',
    category: 'assessment',
    description: 'How many questions a default session serves.',
    editable: true,
    updatedAt: '2024-05-01T09:00:00Z',
  };

  const locked: Setting = {
    ...editable,
    id: '55555555-5555-5555-5555-555555555555',
    key: 'security.jwt.algorithm',
    value: 'RS256',
    valueType: 'STRING',
    editable: false,
  };

  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(adminService.listSettings).mockResolvedValue([editable, locked]);
  });

  it('shows a non-editable setting read-only instead of hiding it', async () => {
    renderWithProviders(<AdminSettingsPage />, {
      route: '/admin/settings',
      user: ADMIN,
    });

    expect(
      (await screen.findAllByText('security.jwt.algorithm')).length,
    ).toBeGreaterThan(0);
    expect(screen.getByLabelText('security.jwt.algorithm')).toBeDisabled();
    expect(screen.getByText('Set at deploy time')).toBeInTheDocument();
  });

  it('only enables save once the value actually changes', async () => {
    vi.mocked(adminService.updateSetting).mockResolvedValue({
      ...editable,
      value: '25',
    });

    renderWithProviders(<AdminSettingsPage />, {
      route: '/admin/settings',
      user: ADMIN,
    });

    const input = await screen.findByLabelText(
      'assessment.default.question.count',
    );
    const save = screen.getAllByRole('button', { name: 'Save' })[0]!;
    expect(save).toBeDisabled();

    await userEvent.clear(input);
    await userEvent.type(input, '25');
    expect(save).toBeEnabled();

    await userEvent.click(save);
    expect(adminService.updateSetting).toHaveBeenCalledWith(
      'assessment.default.question.count',
      '25',
    );
  });
});

describe('AdminAuditPage', () => {
  const event: AuditEvent = {
    id: '66666666-6666-6666-6666-666666666666',
    actorUserId: '77777777-7777-7777-7777-777777777777',
    actorEmail: 'admin@example.com',
    eventType: 'QUESTION_APPROVED',
    resourceType: 'QUESTION',
    resourceId: QUESTION_ID,
    outcome: 'SUCCESS',
    ipAddress: '127.0.0.1',
    userAgent: 'test',
    details: '{}',
    createdAt: '2024-05-01T09:00:00Z',
  };

  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(adminService.listAuditEventTypes).mockResolvedValue([
      'QUESTION_APPROVED',
      'LOGIN_FAILED',
    ]);
    vi.mocked(adminService.listAuditEvents).mockResolvedValue(page([event]));
  });

  it('filters by event type from the first page', async () => {
    renderWithProviders(<AdminAuditPage />, { route: '/admin/audit', user: ADMIN });

    await screen.findByText('admin@example.com');
    await userEvent.selectOptions(
      screen.getByLabelText('Event type'),
      'LOGIN_FAILED',
    );

    expect(adminService.listAuditEvents).toHaveBeenLastCalledWith(
      expect.objectContaining({ eventType: 'LOGIN_FAILED', page: 0 }),
    );
  });
});

describe('AdminCoveragePage', () => {  beforeEach(() => vi.resetAllMocks());

  it('lists the worst-covered skill first', async () => {
    vi.mocked(adminService.getCoverage).mockResolvedValue({
      totalApproved: 100,
      totalPendingReview: 10,
      totalTarget: 200,
      skillsMeetingTarget: 1,
      skillsTracked: 2,
      skills: [
        {
          skillId: '88888888-8888-8888-8888-888888888888',
          skillCode: 'JAVA',
          skillName: 'Java',
          categoryName: 'Languages',
          approvedCount: 90,
          targetCount: 90,
          shortfall: 0,
          percentOfTarget: 100,
          targetMet: true,
          byDifficulty: { EASY: 30, MEDIUM: 40, HARD: 20 },
        },
        {
          skillId: '99999999-9999-9999-9999-999999999999',
          skillCode: 'CONC',
          skillName: 'Concurrency',
          categoryName: 'Languages',
          approvedCount: 10,
          targetCount: 110,
          shortfall: 100,
          percentOfTarget: 9,
          targetMet: false,
          byDifficulty: {},
        },
      ],
    });

    renderWithProviders(<AdminCoveragePage />, {
      route: '/admin/coverage',
      user: ADMIN,
    });

    const rows = await screen.findAllByRole('row');
    // Row 0 is the header; the weakest skill must come first.
    expect(rows[1]).toHaveTextContent('Concurrency');
    expect(rows[2]).toHaveTextContent('Java');
  });
});

describe('AdminImportPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(adminService.listImportBatches).mockResolvedValue([]);
  });

  it('defaults to a dry run so a bad file cannot be committed by accident', async () => {
    vi.mocked(adminService.importQuestions).mockResolvedValue({
      batchId: 'aaaa1111-1111-1111-1111-111111111111',
      filename: 'questions.csv',
      format: 'CSV',
      status: 'COMPLETED',
      dryRun: true,
      totalRows: 3,
      importedCount: 3,
      duplicateCount: 0,
      failedCount: 0,
      createdAt: '2024-05-01T09:00:00Z',
      completedAt: '2024-05-01T09:00:01Z',
      errors: [],
    });

    renderWithProviders(<AdminImportPage />, {
      route: '/admin/import',
      user: ADMIN,
    });

    const toggle = screen.getByLabelText('Validate only — do not save anything');
    expect(toggle).toBeChecked();

    const file = new File(['ref,text'], 'questions.csv', { type: 'text/csv' });
    await userEvent.upload(screen.getByLabelText('Question file'), file);
    await userEvent.click(screen.getByRole('button', { name: 'Validate the file' }));

    expect(adminService.importQuestions).toHaveBeenCalledWith(file, true);
    expect(await screen.findByText('Validation result')).toBeInTheDocument();
  });

  it('lists the rejected rows with their reasons', async () => {
    vi.mocked(adminService.importQuestions).mockResolvedValue({
      batchId: 'bbbb1111-1111-1111-1111-111111111111',
      filename: 'questions.csv',
      format: 'CSV',
      status: 'COMPLETED_WITH_ERRORS',
      dryRun: true,
      totalRows: 2,
      importedCount: 1,
      duplicateCount: 0,
      failedCount: 1,
      createdAt: '2024-05-01T09:00:00Z',
      completedAt: null,
      errors: [
        {
          rowNumber: 2,
          errorCode: 'MISSING_SKILL',
          message: 'No skill matches "Jaav"',
          fieldName: 'skillCode',
          rawRow: null,
        },
      ],
    });

    renderWithProviders(<AdminImportPage />, {
      route: '/admin/import',
      user: ADMIN,
    });

    const file = new File(['ref,text'], 'questions.csv', { type: 'text/csv' });
    await userEvent.upload(screen.getByLabelText('Question file'), file);
    await userEvent.click(screen.getByRole('button', { name: 'Validate the file' }));

    expect(await screen.findByText('No skill matches "Jaav"')).toBeInTheDocument();
  });
});

describe('AdminQuestionBankPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(catalogService.searchSkills).mockResolvedValue({
      content: [],
      page: 0,
      size: 200,
      totalElements: 0,
      totalPages: 0,
      first: true,
      last: true,
    });
    vi.mocked(adminService.searchQuestions).mockResolvedValue(page([question()]));
  });

  it('includes archived questions so the bank can be audited in full', async () => {
    renderWithProviders(<AdminQuestionBankPage />, {
      route: '/admin/questions',
      user: ADMIN,
    });

    await screen.findByText('Q-0101');
    expect(adminService.searchQuestions).toHaveBeenCalledWith(
      expect.objectContaining({ activeOnly: false }),
    );
  });

  it('resets to the first page when a filter changes', async () => {
    renderWithProviders(<AdminQuestionBankPage />, {
      route: '/admin/questions',
      user: ADMIN,
    });

    await screen.findByText('Q-0101');
    await userEvent.selectOptions(
      screen.getByLabelText('Review status'),
      'ARCHIVED',
    );

    expect(adminService.searchQuestions).toHaveBeenLastCalledWith(
      expect.objectContaining({ reviewStatus: 'ARCHIVED', page: 0 }),
    );
  });
});
