import { screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import ProgressPage from '../pages/ProgressPage';
import * as candidateService from '../services/candidateService';
import * as resultService from '../services/resultService';
import type { CandidateProgress, ProgressPoint } from '../types/api';
import { renderWithProviders, withRoles } from './testUtils';

vi.mock('../services/resultService');
vi.mock('../services/candidateService');

// Recharts measures its container, which jsdom reports as 0x0; without a fixed
// size the chart renders nothing at all and the test cannot assert on it.
vi.mock('recharts', async () => {
  const actual = await vi.importActual<typeof import('recharts')>('recharts');
  return {
    ...actual,
    ResponsiveContainer: ({ children }: { children: React.ReactNode }) => (
      <div style={{ width: 600, height: 300 }}>{children}</div>
    ),
  };
});

const POINTS: ProgressPoint[] = [
  {
    sessionId: '11111111-1111-1111-1111-111111111111',
    title: 'First attempt',
    completedAt: '2024-04-01T10:00:00Z',
    overallPercentage: '55.00',
    objectivePercentage: '60.00',
    codingPercentage: '50.00',
    behavioralPercentage: null,
    readinessLevel: 'DEVELOPING',
  },
  {
    sessionId: '22222222-2222-2222-2222-222222222222',
    title: 'Second attempt',
    completedAt: '2024-05-01T10:00:00Z',
    overallPercentage: '78.00',
    objectivePercentage: '80.00',
    codingPercentage: '76.00',
    behavioralPercentage: null,
    readinessLevel: 'APPROACHING',
  },
];

const PROGRESS: CandidateProgress = {
  profileCompletionPercent: 80,
  onboardingCompleted: true,
  targetRoleSelected: true,
  declaredSkillCount: 4,
  focusSkillCount: 2,
  requiredSkillCount: 6,
  requirementsMet: 4,
  readinessPercent: 66,
  gaps: [
    {
      skillId: '33333333-3333-3333-3333-333333333333',
      skillCode: 'CONCURRENCY',
      skillName: 'Concurrency',
      met: false,
    },
  ],
};

describe('ProgressPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it('charts the score history and lists every scored interview', async () => {
    vi.mocked(resultService.getProgressHistory).mockResolvedValue(POINTS);
    vi.mocked(candidateService.getMyProgress).mockResolvedValue(PROGRESS);

    renderWithProviders(<ProgressPage />, {
      route: '/progress',
      user: withRoles('ROLE_CANDIDATE'),
    });

    expect(await screen.findByText('Second attempt')).toBeInTheDocument();
    expect(screen.getByText('First attempt')).toBeInTheDocument();
    expect(
      screen.getByRole('img', { name: 'Score trend over time' }),
    ).toBeInTheDocument();
    expect(screen.getByText('78.0%')).toBeInTheDocument();
  });

  it('shows the unmet skill gaps for the target role', async () => {
    vi.mocked(resultService.getProgressHistory).mockResolvedValue(POINTS);
    vi.mocked(candidateService.getMyProgress).mockResolvedValue(PROGRESS);

    renderWithProviders(<ProgressPage />, {
      route: '/progress',
      user: withRoles('ROLE_CANDIDATE'),
    });

    expect(await screen.findByText('Concurrency')).toBeInTheDocument();
    expect(screen.getByText('Missing')).toBeInTheDocument();
    expect(
      screen.getByText('4 of 6 required skills declared (66% ready).'),
    ).toBeInTheDocument();
  });

  it('invites a first interview when nothing has been scored yet', async () => {
    vi.mocked(resultService.getProgressHistory).mockResolvedValue([]);
    vi.mocked(candidateService.getMyProgress).mockResolvedValue({
      ...PROGRESS,
      gaps: [],
    });

    renderWithProviders(<ProgressPage />, {
      route: '/progress',
      user: withRoles('ROLE_CANDIDATE'),
    });

    expect(
      await screen.findByRole('link', { name: 'Take your first one' }),
    ).toBeInTheDocument();
  });
});
