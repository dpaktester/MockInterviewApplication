import Editor from '@monaco-editor/react';
import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import Alert from './Alert';
import Spinner from './Spinner';
import { getChallenge, runCode, submitCode } from '../services/codingService';
import { errorMessage } from '../utils/errors';
import type { Submission } from '../types/api';

/** Monaco's language id for a backend language code. */
const MONACO_LANGUAGE: Record<string, string> = {
  JAVA: 'java',
  PYTHON: 'python',
  JAVASCRIPT: 'javascript',
  TYPESCRIPT: 'typescript',
  CSHARP: 'csharp',
  CPP: 'cpp',
  C: 'c',
  GO: 'go',
  RUBY: 'ruby',
  RUST: 'rust',
  KOTLIN: 'kotlin',
  SQL: 'sql',
};

interface Props {
  challengeId: string;
  assessmentQuestionId: string;
  /** The source already saved as the answer, so a resume restores the work. */
  initialSource: string;
  onSourceChange: (source: string) => void;
}

/**
 * The coding half of the runner: problem statement, editor, sample cases.
 *
 * The source code is mirrored up to the runner as the answer text so an
 * autosaved interview can be resumed with the candidate's work intact. That
 * matters more than it sounds: a submission is only recorded when the
 * candidate presses Submit, so without the mirror a browser crash mid-problem
 * would lose everything typed.
 */
export default function CodingWorkspace({
  challengeId,
  assessmentQuestionId,
  initialSource,
  onSourceChange,
}: Props) {
  const challenge = useQuery({
    queryKey: ['coding', 'challenge', challengeId],
    queryFn: () => getChallenge(challengeId),
    staleTime: 10 * 60 * 1000,
  });

  const [language, setLanguage] = useState<string>('');
  const [source, setSource] = useState(initialSource);
  const [result, setResult] = useState<Submission | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const languages = useMemo(
    () => challenge.data?.languages ?? [],
    [challenge.data],
  );

  // Pick the first offered language once the challenge arrives. Only the
  // starter code of an *untouched* problem is loaded, so a resumed attempt is
  // never overwritten by the template.
  useEffect(() => {
    if (!languages.length || language) return;
    const first = languages[0];
    if (!first) return;
    setLanguage(first.language);
    if (!initialSource) {
      const starter = first.starterCode ?? '';
      setSource(starter);
      onSourceChange(starter);
    }
  }, [languages, language, initialSource, onSourceChange]);

  const run = useMutation({
    mutationFn: () =>
      runCode(challengeId, { language, sourceCode: source, assessmentQuestionId }),
    onSuccess: (data) => {
      setResult(data);
      setActionError(null);
    },
    onError: (error) => setActionError(errorMessage(error)),
  });

  const submit = useMutation({
    mutationFn: () =>
      submitCode(challengeId, {
        language,
        sourceCode: source,
        assessmentQuestionId,
      }),
    onSuccess: (data) => {
      setResult(data);
      setActionError(null);
    },
    onError: (error) => setActionError(errorMessage(error)),
  });

  if (challenge.isLoading) return <Spinner label="Loading the challenge" />;
  if (challenge.isError) {
    return <Alert tone="error">{errorMessage(challenge.error)}</Alert>;
  }

  const data = challenge.data!;
  const busy = run.isPending || submit.isPending;
  const canExecute = data.executionAvailable && !busy && source.trim().length > 0;

  return (
    <div className="nrp-workspace">
      <section className="nrp-workspace__problem" aria-label="Problem statement">
        <pre className="nrp-output">{data.problemStatement}</pre>
        {data.constraintsText ? (
          <>
            <h4>Constraints</h4>
            <pre className="nrp-output">{data.constraintsText}</pre>
          </>
        ) : null}
        <dl className="nrp-workspace__limits">
          <div>
            <dt>Time limit</dt>
            <dd>{(data.timeLimitMs / 1000).toFixed(1)} s</dd>
          </div>
          <div>
            <dt>Memory limit</dt>
            <dd>{data.memoryLimitMb} MB</dd>
          </div>
          <div>
            <dt>Hidden tests</dt>
            <dd>{data.hiddenTestCount}</dd>
          </div>
        </dl>
        {data.publicTestCases.length > 0 ? (
          <>
            <h4>Sample cases</h4>
            <ul className="nrp-workspace__samples">
              {data.publicTestCases.map((testCase) => (
                <li key={testCase.id}>
                  <strong>{testCase.name}</strong>
                  <pre>
                    in: {testCase.stdin ?? '(none)'}
                    {'\n'}out: {testCase.expectedOutput ?? '(none)'}
                  </pre>
                </li>
              ))}
            </ul>
          </>
        ) : null}
      </section>

      <section className="nrp-workspace__editor" aria-label="Your solution">
        <div className="nrp-workspace__toolbar">
          <label htmlFor="code-language">Language</label>
          <select
            id="code-language"
            value={language}
            disabled={busy}
            onChange={(event) => {
              const next = event.target.value;
              setLanguage(next);
              // Only offer the new starter code when nothing has been written
              // yet; silently discarding a candidate's work on a stray
              // dropdown change would be unforgivable mid-interview.
              if (!source.trim()) {
                const starter =
                  languages.find((l) => l.language === next)?.starterCode ?? '';
                setSource(starter);
                onSourceChange(starter);
              }
            }}
          >
            {languages.map((option) => (
              <option key={option.language} value={option.language}>
                {option.displayName}
              </option>
            ))}
          </select>
          <button
            type="button"
            className="nrp-button nrp-button--secondary"
            disabled={!canExecute}
            onClick={() => run.mutate()}
          >
            {run.isPending ? 'Running…' : 'Run samples'}
          </button>
          <button
            type="button"
            className="nrp-button"
            disabled={!canExecute}
            onClick={() => submit.mutate()}
          >
            {submit.isPending ? 'Submitting…' : 'Submit code'}
          </button>
        </div>

        {!data.executionAvailable ? (
          <Alert tone="warning">
            {data.executionUnavailableReason ??
              'The code runner is unavailable.'}{' '}
            Your code is still saved with your answer.
          </Alert>
        ) : null}
        {actionError ? <Alert tone="error">{actionError}</Alert> : null}

        <div className="nrp-workspace__host">
          <Editor
            height="100%"
            language={MONACO_LANGUAGE[language] ?? 'plaintext'}
            value={source}
            theme="vs-dark"
            options={{ minimap: { enabled: false }, fontSize: 14 }}
            onChange={(value) => {
              const next = value ?? '';
              setSource(next);
              onSourceChange(next);
            }}
          />
        </div>

        {result ? <ResultPanel submission={result} /> : null}
      </section>
    </div>
  );
}

function ResultPanel({ submission }: { submission: Submission }) {
  return (
    <section className="nrp-workspace__result" aria-label="Execution result">
      <h4>
        {submission.kind === 'SUBMIT' ? 'Submission' : 'Sample run'}:{' '}
        {submission.status}
      </h4>
      <p>
        {submission.passedTests} of {submission.totalTests} tests passed
        {submission.hiddenTestCount > 0
          ? ` (including ${submission.hiddenTestsPassed} of ${submission.hiddenTestCount} hidden)`
          : ''}
        .
      </p>
      {submission.compileOutput ? (
        <pre className="nrp-output">{submission.compileOutput}</pre>
      ) : null}
      {submission.results.length > 0 ? (
        <table className="nrp-table">
          <thead>
            <tr>
              <th scope="col">Case</th>
              <th scope="col">Result</th>
              <th scope="col">Output</th>
              <th scope="col">Time</th>
            </tr>
          </thead>
          <tbody>
            {submission.results.map((row, index) => (
              <tr key={`${row.testCaseName}-${index}`}>
                <td>{row.testCaseName}</td>
                <td>{row.passed ? 'Passed' : row.status}</td>
                <td>
                  <pre className="nrp-output">{row.stderr || row.stdout || ''}</pre>
                </td>
                <td>{row.executionTimeMs != null ? `${row.executionTimeMs} ms` : '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : null}
    </section>
  );
}
