import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import ResultPage from '../pages/ResultPage';
import * as resultService from '../services/resultService';
import type { Result, SectionScore } from '../types/api';
import { renderWithProviders, withRoles } from './testUtils';

vi.mock('../services/resultService');

const SESSION_ID = '11111111-1111-1111-1111-111111111111';

function section(name: string, selected: boolean): SectionScore {
  return {
    section: name,
    selected,
    score: selected ? '8.00' : null,
    maxScore: selected ? '10.00' : null,
    percentage: selected ? '80.00' : null,
    configuredWeight: '50.00',
    normalizedWeight: selected ? '50.00' : '0.00',
    weightedContribution: selected ? '40.00' : '0.00',
  };
}

function result(overrides: Partial<Result> = {}): Result {
  return {
    resultId: '22222222-2222-2222-2222-222222222222',
    sessionId: SESSION_ID,
    sessionTitle: 'Backend engineer mock',
    sessionStatus: 'SCORED',
    overallScore: '16.00',
    overallPercentage: '80.00',
    readinessLevel: 'READY',
    readinessLabel: 'Ready',
    readinessGuidance: 'Keep practising system design.',
    objective: section('OBJECTIVE', true),
    coding: section('CODING', true),
    behavioral: section('BEHAVIORAL', false),
    codingTestPassRate: '75.00',
    codeQualityFeedback: ['Add input validation.'],
    totalTimeSeconds: 930,
    questionsAttempted: 8,
    questionsTotal: 10,
    skillScores: [
      {
        skillId: '33333333-3333-3333-3333-333333333333',
        skillName: 'Java',
        score: '4.00',
        maxScore: '5.00',
        percentage: '80.00',
        questionsAttempted: 5,
        questionsCorrect: 4,
      },
    ],
    topicScores: [
      {
        label: 'Collections',
        score: '2.00',
        maxScore: '2.00',
        percentage: '100.00',
        questionsAttempted: 2,
        questionsCorrect: 2,
      },
    ],
    difficultyScores: [],
    strengths: ['Strong on collections'],
    improvementAreas: ['Concurrency'],
    recommendedTopics: ['Threads'],
    suggestedPractice: [
      {
        questionId: '44444444-4444-4444-4444-444444444444',
        publicRef: 'Q-0042',
        questionText: 'Explain the happens-before relationship.',
        skill: 'Java',
        topic: 'Concurrency',
        difficulty: 'MEDIUM',
        reason: 'Missed a related question',
      },
    ],
    calculation: [
      {
        label: 'Objective section',
        formula: '8 / 10 * 100',
        result: '80.00%',
        note: null,
      },
    ],
    requiresHumanReview: false,
    computedAt: '2024-05-01T10:00:00Z',
    disclaimer: 'This is a practice assessment result.',
    ...overrides,
  };
}

function renderPage() {
  return renderWithProviders(
    <Routes>
      <Route path="/results/:id" element={<ResultPage />} />
    </Routes>,
    { route: `/results/${SESSION_ID}`, user: withRoles('ROLE_CANDIDATE') },
  );
}

describe('ResultPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it('shows the headline score, readiness and breakdowns', async () => {
    vi.mocked(resultService.getResult).mockResolvedValue(result());

    renderPage();

    expect(await screen.findByText('Backend engineer mock')).toBeInTheDocument();
    expect(screen.getAllByText('80.0%').length).toBeGreaterThan(0);
    expect(screen.getByText('Ready')).toBeInTheDocument();
    expect(screen.getByText('8/10')).toBeInTheDocument();
    expect(screen.getByText('15m 30s')).toBeInTheDocument();
    expect(screen.getByRole('row', { name: /Java/ })).toBeInTheDocument();
    expect(screen.getByText('Strong on collections')).toBeInTheDocument();
    expect(screen.getByText(/happens-before/)).toBeInTheDocument();
  });

  it('marks an unselected section rather than scoring it', async () => {
    vi.mocked(resultService.getResult).mockResolvedValue(result());

    renderPage();

    const row = await screen.findByRole('row', { name: /BEHAVIORAL/ });
    expect(row).toHaveTextContent('Not selected');
  });

  it('warns while a human review is still outstanding', async () => {
    vi.mocked(resultService.getResult).mockResolvedValue(
      result({ requiresHumanReview: true }),
    );

    renderPage();

    expect(await screen.findByText('Provisional score')).toBeInTheDocument();
  });

  it('downloads the CSV export through the API client', async () => {
    vi.mocked(resultService.getResult).mockResolvedValue(result());
    vi.mocked(resultService.downloadResultExport).mockResolvedValue(
      new Blob(['a,b'], { type: 'text/csv' }),
    );
    const createObjectURL = vi.fn(() => 'blob:result');
    const revokeObjectURL = vi.fn();
    Object.assign(URL, { createObjectURL, revokeObjectURL });

    renderPage();
    await userEvent.click(await screen.findByRole('button', { name: 'Export CSV' }));

    await waitFor(() => {
      expect(resultService.downloadResultExport).toHaveBeenCalledWith(
        SESSION_ID,
        'csv',
      );
    });
    expect(createObjectURL).toHaveBeenCalled();
  });

  it('always shows the practice-only disclaimer', async () => {
    vi.mocked(resultService.getResult).mockResolvedValue(result());

    renderPage();

    expect(
      await screen.findByText('This is a practice assessment result.'),
    ).toBeInTheDocument();
  });
});
