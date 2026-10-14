import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Route, Routes } from 'react-router-dom';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import InterviewRunnerPage from '../pages/InterviewRunnerPage';
import * as assessmentService from '../services/assessmentService';
import * as codingService from '../services/codingService';
import { renderWithProviders, withRoles } from './testUtils';
import type {
  Challenge,
  ServedQuestion,
  Session,
  Submission,
} from '../types/api';

vi.mock('../services/assessmentService');
vi.mock('../services/codingService');

// Monaco needs a real DOM measurement layer that jsdom does not provide, so
// the editor is swapped for a plain textarea. The component under test owns
// the source state either way, which is what these tests assert on.
vi.mock('@monaco-editor/react', () => ({
  default: ({
    value,
    onChange,
  }: {
    value: string;
    onChange: (value: string) => void;
  }) => (
    <textarea
      aria-label="Code editor"
      value={value}
      onChange={(event) => onChange(event.target.value)}
    />
  ),
}));

const SESSION_ID = 'session-1';

function session(overrides: Partial<Session> = {}): Session {
  return {
    id: SESSION_ID,
    title: 'Backend Engineer mock interview',
    status: 'IN_PROGRESS',
    mode: 'FULL_INTERVIEW',
    adaptive: false,
    difficultyPreference: 'BALANCED',
    requestedDurationMinutes: 60,
    experienceMonthsSnapshot: 36,
    objectiveWeight: 60,
    codingWeight: 40,
    behavioralWeight: 0,
    jobRoleId: 'role-1',
    jobRoleTitle: 'Backend Engineer',
    totalQuestions: 2,
    startedAt: '2026-01-01T10:00:00Z',
    expiresAt: null,
    submittedAt: null,
    secondsRemaining: 3600,
    sections: [],
    warnings: [],
    createdAt: '2026-01-01T09:00:00Z',
    ...overrides,
  };
}

function mcq(overrides: Partial<ServedQuestion> = {}): ServedQuestion {
  return {
    assessmentQuestionId: 'aq-1',
    sectionId: 'sec-1',
    sectionType: 'OBJECTIVE',
    displayOrder: 0,
    publicRef: 'Q-0001',
    questionText: 'Which collection preserves insertion order?',
    questionType: 'MCQ_SINGLE',
    difficulty: 'MEDIUM',
    topic: 'Collections',
    subtopic: null,
    skillName: 'Java',
    maxScore: 1,
    estimatedTimeSeconds: 60,
    status: 'PENDING',
    options: [
      { id: 'opt-a', label: 'A', text: 'LinkedHashMap', displayOrder: 0 },
      { id: 'opt-b', label: 'B', text: 'HashMap', displayOrder: 1 },
    ],
    savedAnswer: null,
    codingChallengeId: null,
    ...overrides,
  };
}

function coding(overrides: Partial<ServedQuestion> = {}): ServedQuestion {
  return mcq({
    assessmentQuestionId: 'aq-2',
    sectionId: 'sec-2',
    sectionType: 'CODING',
    displayOrder: 1,
    publicRef: 'Q-0002',
    questionText: 'Reverse a linked list',
    questionType: 'CODING_CHALLENGE',
    options: [],
    codingChallengeId: 'chal-1',
    maxScore: 10,
    ...overrides,
  });
}

function challenge(overrides: Partial<Challenge> = {}): Challenge {
  return {
    id: 'chal-1',
    questionId: 'q-2',
    problemStatement: 'Reverse the list in place.',
    constraintsText: null,
    inputSpec: null,
    outputSpec: null,
    sampleIoJson: null,
    challengeKind: 'ALGORITHM',
    timeLimitMs: 30000,
    memoryLimitMb: 256,
    languages: [
      {
        language: 'JAVA',
        displayName: 'Java 21',
        fileExtension: 'java',
        starterCode: 'class Main { }',
      },
    ],
    publicTestCases: [],
    hiddenTestCount: 3,
    executionAvailable: true,
    executionUnavailableReason: null,
    ...overrides,
  };
}

function renderRunner() {
  return renderWithProviders(
    <Routes>
      <Route path="/interviews/:id" element={<InterviewRunnerPage />} />
    </Routes>,
    { route: `/interviews/${SESSION_ID}`, user: withRoles('ROLE_CANDIDATE') },
  );
}

describe('InterviewRunnerPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(assessmentService.getSession).mockResolvedValue(session());
    vi.mocked(assessmentService.listQuestions).mockResolvedValue([mcq()]);
    vi.mocked(assessmentService.saveAnswer).mockImplementation(
      async (_id, questionId) => mcq({ assessmentQuestionId: questionId, status: 'ANSWERED' }),
    );
    vi.mocked(codingService.getChallenge).mockResolvedValue(challenge());
  });

  it('asks the candidate to start a session that has not begun', async () => {
    vi.mocked(assessmentService.getSession).mockResolvedValue(
      session({ status: 'CREATED', secondsRemaining: null, startedAt: null }),
    );
    renderRunner();

    expect(
      await screen.findByRole('button', { name: 'Start the interview' }),
    ).toBeInTheDocument();
    expect(assessmentService.listQuestions).not.toHaveBeenCalled();
  });

  it('autosaves a selected option after the debounce', async () => {
    const user = userEvent.setup();
    renderRunner();

    await user.click(
      await screen.findByRole('radio', { name: /LinkedHashMap/ }),
    );

    await waitFor(
      () =>
        expect(assessmentService.saveAnswer).toHaveBeenCalledWith(
          SESSION_ID,
          'aq-1',
          expect.objectContaining({ selectedOptionIds: ['opt-a'] }),
        ),
      { timeout: 4000 },
    );
  });

  it('saves a flag immediately rather than waiting for the debounce', async () => {
    const user = userEvent.setup();
    renderRunner();

    await user.click(
      await screen.findByRole('button', { name: 'Flag for review' }),
    );

    await waitFor(() =>
      expect(assessmentService.saveAnswer).toHaveBeenCalledWith(
        SESSION_ID,
        'aq-1',
        expect.objectContaining({ flagged: true }),
      ),
    );
  });

  it('opens the code editor for a coding question', async () => {
    vi.mocked(assessmentService.listQuestions).mockResolvedValue([coding()]);
    renderRunner();

    expect(await screen.findByLabelText('Code editor')).toBeInTheDocument();
    expect(codingService.getChallenge).toHaveBeenCalledWith('chal-1');
    expect(
      screen.getByRole('button', { name: 'Run samples' }),
    ).toBeEnabled();
  });

  it('disables run and submit when the sandbox is unavailable', async () => {
    vi.mocked(assessmentService.listQuestions).mockResolvedValue([coding()]);
    vi.mocked(codingService.getChallenge).mockResolvedValue(
      challenge({
        executionAvailable: false,
        executionUnavailableReason: 'The code runner is offline.',
      }),
    );
    renderRunner();

    expect(
      await screen.findByText(/The code runner is offline/),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Run samples' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Submit code' })).toBeDisabled();
  });

  it('runs the public samples and reports the outcome', async () => {
    const user = userEvent.setup();
    vi.mocked(assessmentService.listQuestions).mockResolvedValue([coding()]);
    const submission: Submission = {
      id: 'sub-1',
      challengeId: 'chal-1',
      kind: 'RUN',
      language: 'JAVA',
      status: 'COMPLETED',
      statusDetail: null,
      compileOutput: null,
      totalTests: 2,
      passedTests: 2,
      hiddenTestCount: 0,
      hiddenTestsPassed: 0,
      score: null,
      maxScore: null,
      totalTimeMs: 120,
      maxMemoryKb: 2048,
      createdAt: '2026-01-01T10:05:00Z',
      completedAt: '2026-01-01T10:05:02Z',
      results: [
        {
          testCaseName: 'sample-1',
          status: 'PASSED',
          passed: true,
          stdout: 'ok',
          stderr: null,
          exitCode: 0,
          executionTimeMs: 60,
          memoryKb: 1024,
        },
      ],
    };
    vi.mocked(codingService.runCode).mockResolvedValue(submission);
    renderRunner();

    await user.click(await screen.findByRole('button', { name: 'Run samples' }));

    expect(await screen.findByText(/2 of 2 tests passed/)).toBeInTheDocument();
    expect(codingService.runCode).toHaveBeenCalledWith(
      'chal-1',
      expect.objectContaining({
        language: 'JAVA',
        assessmentQuestionId: 'aq-2',
      }),
    );
  });

  it('refuses to skip a question that already has an answer', async () => {
    const user = userEvent.setup();
    renderRunner();

    const skip = await screen.findByRole('button', { name: 'Skip' });
    expect(skip).toBeEnabled();

    await user.click(screen.getByRole('radio', { name: /LinkedHashMap/ }));
    expect(screen.getByRole('button', { name: 'Skip' })).toBeDisabled();
  });
});
