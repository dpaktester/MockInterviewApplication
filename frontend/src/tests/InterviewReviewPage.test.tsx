import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Route, Routes } from 'react-router-dom';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import InterviewReviewPage from '../pages/InterviewReviewPage';
import * as assessmentService from '../services/assessmentService';
import { renderWithProviders, withRoles } from './testUtils';
import type { AnswerState, Session } from '../types/api';

vi.mock('../services/assessmentService');

const navigate = vi.fn();
vi.mock('react-router-dom', async () => {
  const actual = await vi.importActual<typeof import('react-router-dom')>(
    'react-router-dom',
  );
  return { ...actual, useNavigate: () => navigate };
});

const SESSION_ID = 'session-1';

const session: Session = {
  id: SESSION_ID,
  title: 'Backend Engineer mock interview',
  status: 'IN_PROGRESS',
  mode: 'FULL_INTERVIEW',
  adaptive: false,
  difficultyPreference: 'BALANCED',
  requestedDurationMinutes: 60,
  experienceMonthsSnapshot: 36,
  objectiveWeight: 100,
  codingWeight: 0,
  behavioralWeight: 0,
  jobRoleId: 'role-1',
  jobRoleTitle: 'Backend Engineer',
  totalQuestions: 3,
  startedAt: '2026-01-01T10:00:00Z',
  expiresAt: null,
  submittedAt: null,
  secondsRemaining: 1200,
  sections: [],
  warnings: [],
  createdAt: '2026-01-01T09:00:00Z',
};

const states: AnswerState[] = [
  {
    assessmentQuestionId: 'aq-1',
    displayOrder: 0,
    sectionId: 'sec-1',
    status: 'ANSWERED',
    attempted: true,
    timeSpentSeconds: 40,
  },
  {
    assessmentQuestionId: 'aq-2',
    displayOrder: 1,
    sectionId: 'sec-1',
    status: 'FLAGGED',
    attempted: true,
    timeSpentSeconds: 65,
  },
  {
    assessmentQuestionId: 'aq-3',
    displayOrder: 2,
    sectionId: 'sec-1',
    status: 'PENDING',
    attempted: false,
    timeSpentSeconds: 0,
  },
];

function renderReview() {
  return renderWithProviders(
    <Routes>
      <Route path="/interviews/:id/review" element={<InterviewReviewPage />} />
    </Routes>,
    {
      route: `/interviews/${SESSION_ID}/review`,
      user: withRoles('ROLE_CANDIDATE'),
    },
  );
}

describe('InterviewReviewPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(assessmentService.getSession).mockResolvedValue(session);
    vi.mocked(assessmentService.reviewSession).mockResolvedValue(states);
    vi.mocked(assessmentService.submitSession).mockResolvedValue({
      ...session,
      status: 'SUBMITTED',
      submittedAt: '2026-01-01T10:30:00Z',
    });
  });

  it('counts what has been answered, flagged and left alone', async () => {
    renderReview();

    const answered = await screen.findByText('Answered');
    expect(answered.previousSibling).toHaveTextContent('1');
    expect(screen.getByText('Flagged').previousSibling).toHaveTextContent('1');
    expect(
      screen.getByText('Not attempted').previousSibling,
    ).toHaveTextContent('1');
  });

  it('requires a second, explicit click before submitting', async () => {
    const user = userEvent.setup();
    renderReview();

    await user.click(
      await screen.findByRole('button', { name: 'Submit interview' }),
    );
    expect(assessmentService.submitSession).not.toHaveBeenCalled();
    expect(
      screen.getByText(/1 question\(s\) will be scored as unanswered/),
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Yes, submit now' }));

    await waitFor(() =>
      expect(assessmentService.submitSession).toHaveBeenCalledWith(SESSION_ID),
    );
    expect(navigate).toHaveBeenCalledWith(`/results/${SESSION_ID}`);
  });

  it('offers no submit button once the interview is closed', async () => {
    vi.mocked(assessmentService.getSession).mockResolvedValue({
      ...session,
      status: 'SUBMITTED',
    });
    renderReview();

    expect(
      await screen.findByText(/already been submitted/),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Submit interview' }),
    ).not.toBeInTheDocument();
  });
});
