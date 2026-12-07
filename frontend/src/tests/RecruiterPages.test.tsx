import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import RecruiterQueuePage from '../pages/RecruiterQueuePage';
import RecruiterSessionPage from '../pages/RecruiterSessionPage';
import * as recruiterService from '../services/recruiterService';
import * as resultService from '../services/resultService';
import type { Page, RecruiterAnswer, RecruiterSession } from '../types/api';
import { renderWithProviders, withRoles } from './testUtils';

vi.mock('../services/recruiterService');
vi.mock('../services/resultService');

const SESSION_ID = '11111111-1111-1111-1111-111111111111';
const ANSWER_ID = '55555555-5555-5555-5555-555555555555';

function session(overrides: Partial<RecruiterSession> = {}): RecruiterSession {
  return {
    sessionId: SESSION_ID,
    candidateId: '22222222-2222-2222-2222-222222222222',
    candidateName: 'Asha Rao',
    candidateEmail: 'asha@example.com',
    title: 'Backend engineer mock',
    jobRoleTitle: 'Backend Engineer',
    status: 'SUBMITTED',
    submittedAt: '2024-05-01T10:00:00Z',
    createdAt: '2024-05-01T09:00:00Z',
    overallPercentage: '72.00',
    readinessLevel: 'APPROACHING',
    requiresHumanReview: true,
    scored: true,
    ...overrides,
  };
}

function queuePage(content: RecruiterSession[]): Page<RecruiterSession> {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: 1,
    first: true,
    last: true,
  };
}

function answer(overrides: Partial<RecruiterAnswer> = {}): RecruiterAnswer {
  return {
    answerId: ANSWER_ID,
    assessmentQuestionId: '66666666-6666-6666-6666-666666666666',
    displayOrder: 0,
    publicRef: 'Q-0001',
    questionText: 'Describe a time you resolved a production incident.',
    questionType: 'SHORT_ANSWER',
    section: 'BEHAVIORAL',
    expectedAnswer: 'Looks for structure: context, action, outcome.',
    rubricJson: null,
    answerText: 'We rolled back the deploy and added an alert.',
    booleanAnswer: null,
    correct: null,
    awardedScore: null,
    maxScore: '5.00',
    autoScored: false,
    evaluationSource: 'NONE',
    evaluatorNotes: null,
    requiresHumanReview: true,
    timeSpentSeconds: 120,
    answeredAt: '2024-05-01T09:30:00Z',
    ...overrides,
  };
}

describe('RecruiterQueuePage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it('lists the queue and flags the sessions needing a human score', async () => {
    vi.mocked(recruiterService.listQueue).mockResolvedValue(
      queuePage([session()]),
    );

    renderWithProviders(<RecruiterQueuePage />, {
      route: '/recruiter/queue',
      user: withRoles('ROLE_RECRUITER'),
    });

    expect(await screen.findByText('Asha Rao')).toBeInTheDocument();
    expect(screen.getByText('72.0%')).toBeInTheDocument();
    expect(screen.getByText('Needs review')).toBeInTheDocument();
  });

  it('re-queries from the first page when the status filter changes', async () => {
    vi.mocked(recruiterService.listQueue).mockResolvedValue(
      queuePage([session()]),
    );

    renderWithProviders(<RecruiterQueuePage />, {
      route: '/recruiter/queue',
      user: withRoles('ROLE_RECRUITER'),
    });

    await screen.findByText('Asha Rao');
    await userEvent.selectOptions(screen.getByLabelText('Status'), 'SCORED');

    expect(recruiterService.listQueue).toHaveBeenLastCalledWith(
      expect.objectContaining({ status: 'SCORED', page: 0 }),
    );
  });

  it('says so when nothing matches rather than showing an empty table', async () => {
    vi.mocked(recruiterService.listQueue).mockResolvedValue(queuePage([]));

    renderWithProviders(<RecruiterQueuePage />, {
      route: '/recruiter/queue',
      user: withRoles('ROLE_RECRUITER'),
    });

    expect(
      await screen.findByText('No sessions match this filter.'),
    ).toBeInTheDocument();
  });
});

describe('RecruiterSessionPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(recruiterService.listRubrics).mockResolvedValue([
      {
        id: '77777777-7777-7777-7777-777777777777',
        code: 'COMM',
        competency: 'Communication',
        name: 'Clarity',
        description: 'Is the answer structured and specific?',
        maxScore: '5.00',
        criteriaJson: null,
        active: true,
      },
    ]);
    vi.mocked(recruiterService.listRubricScores).mockResolvedValue([]);
    vi.mocked(recruiterService.getInterviewFeedback).mockResolvedValue([]);
  });

  function render() {
    return renderWithProviders(
      <Routes>
        <Route path="/recruiter/sessions/:id" element={<RecruiterSessionPage />} />
      </Routes>,
      {
        route: `/recruiter/sessions/${SESSION_ID}`,
        user: withRoles('ROLE_RECRUITER'),
      },
    );
  }

  it('shows the answer alongside the model answer', async () => {
    vi.mocked(recruiterService.listAnswers).mockResolvedValue([answer()]);

    render();

    expect(
      await screen.findByText('We rolled back the deploy and added an alert.'),
    ).toBeInTheDocument();
    expect(screen.getByText('Model answer')).toBeInTheDocument();
  });

  it('offers rubric scoring only for answers awaiting a human', async () => {
    vi.mocked(recruiterService.listAnswers).mockResolvedValue([
      answer(),
      answer({
        answerId: '88888888-8888-8888-8888-888888888888',
        displayOrder: 1,
        publicRef: 'Q-0002',
        questionType: 'MCQ_SINGLE',
        requiresHumanReview: false,
        correct: true,
        awardedScore: '1.00',
        maxScore: '1.00',
        autoScored: true,
      }),
    ]);

    render();

    await screen.findByText('1. Q-0001');
    expect(screen.getAllByText('Rubric scoring')).toHaveLength(1);
  });

  it('refuses to save a rubric score without enough evidence', async () => {
    vi.mocked(recruiterService.listAnswers).mockResolvedValue([answer()]);

    render();

    await screen.findByText('Rubric scoring');
    const save = screen.getByRole('button', { name: 'Save the score' });
    expect(save).toBeDisabled();

    await userEvent.selectOptions(
      screen.getByLabelText('Rubric'),
      '77777777-7777-7777-7777-777777777777',
    );
    await userEvent.type(screen.getByLabelText(/^Score/), '4');
    await userEvent.type(screen.getByLabelText(/Evidence/), 'too short');
    expect(save).toBeDisabled();

    await userEvent.type(screen.getByLabelText(/Evidence/), ' but now long enough');
    expect(save).toBeEnabled();
  });

  it('posts the rubric score against the answer id', async () => {
    vi.mocked(recruiterService.listAnswers).mockResolvedValue([answer()]);
    vi.mocked(recruiterService.saveRubricScore).mockResolvedValue({
      id: '99999999-9999-9999-9999-999999999999',
      rubricId: '77777777-7777-7777-7777-777777777777',
      rubricCode: 'COMM',
      competency: 'Communication',
      rubricName: 'Clarity',
      score: '4.00',
      maxScore: '5.00',
      evidence: 'Gave a concrete rollback and a follow-up alert.',
      rationale: null,
      aiAssisted: false,
      reviewed: true,
      reviewedAt: '2024-05-02T09:00:00Z',
    });

    render();

    await screen.findByText('Rubric scoring');
    await userEvent.selectOptions(
      screen.getByLabelText('Rubric'),
      '77777777-7777-7777-7777-777777777777',
    );
    await userEvent.type(screen.getByLabelText(/^Score/), '4');
    await userEvent.type(
      screen.getByLabelText(/Evidence/),
      'Gave a concrete rollback and a follow-up alert.',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Save the score' }));

    expect(recruiterService.saveRubricScore).toHaveBeenCalledWith(ANSWER_ID, {
      rubricId: '77777777-7777-7777-7777-777777777777',
      score: 4,
      evidence: 'Gave a concrete rollback and a follow-up alert.',
    });
  });

  it('saves the confidential write-up', async () => {
    vi.mocked(recruiterService.listAnswers).mockResolvedValue([answer()]);
    vi.mocked(recruiterService.saveInterviewFeedback).mockResolvedValue({
      id: 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
      sessionId: SESSION_ID,
      recruiterId: 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb',
      recruiterName: 'Rae Recruiter',
      overallRecommendation: 'YES',
      strengths: 'Clear incident narrative',
      concerns: null,
      notes: null,
      competencyRatingsJson: null,
      createdAt: '2024-05-02T09:00:00Z',
      updatedAt: '2024-05-02T09:00:00Z',
    });

    render();

    await screen.findByText('Your write-up');
    await userEvent.selectOptions(
      screen.getByLabelText('Overall recommendation'),
      'YES',
    );
    await userEvent.type(
      screen.getByLabelText('Strengths'),
      'Clear incident narrative',
    );
    await userEvent.click(
      screen.getByRole('button', { name: 'Save the write-up' }),
    );

    expect(recruiterService.saveInterviewFeedback).toHaveBeenCalledWith(
      SESSION_ID,
      expect.objectContaining({
        overallRecommendation: 'YES',
        strengths: 'Clear incident narrative',
      }),
    );
  });

  it('recomputes the result after scoring', async () => {
    vi.mocked(recruiterService.listAnswers).mockResolvedValue([answer()]);
    vi.mocked(resultService.recomputeResult).mockResolvedValue(
      {} as Awaited<ReturnType<typeof resultService.recomputeResult>>,
    );

    render();

    await screen.findByText('Session review');
    await userEvent.click(
      screen.getByRole('button', { name: 'Recompute the score' }),
    );

    expect(resultService.recomputeResult).toHaveBeenCalledWith(SESSION_ID);
    expect(
      await screen.findByText('The result has been recomputed.'),
    ).toBeInTheDocument();
  });
});
