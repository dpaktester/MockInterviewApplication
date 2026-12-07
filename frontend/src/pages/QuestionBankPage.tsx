import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { searchSkills } from '../services/catalogService';
import {
  createQuestion,
  listMyQuestions,
  submitForReview,
} from '../services/questionService';
import { errorMessage } from '../utils/errors';
import type { Difficulty, QuestionOptionInput, QuestionType } from '../types/api';

const AUTHORABLE_TYPES: QuestionType[] = [
  'MCQ_SINGLE',
  'MCQ_MULTI',
  'TRUE_FALSE',
  'SHORT_ANSWER',
  'LONG_FORM',
];

const DIFFICULTIES: Difficulty[] = ['EASY', 'MEDIUM', 'HARD', 'EXPERT'];

const EMPTY_OPTIONS: QuestionOptionInput[] = [
  { label: 'A', text: '', correct: false, displayOrder: 1 },
  { label: 'B', text: '', correct: false, displayOrder: 2 },
  { label: 'C', text: '', correct: false, displayOrder: 3 },
  { label: 'D', text: '', correct: false, displayOrder: 4 },
];

function needsOptions(type: QuestionType) {
  return type === 'MCQ_SINGLE' || type === 'MCQ_MULTI';
}

/**
 * Author a question and track it through review.
 *
 * Candidates and administrators may write questions; a recruiter may not,
 * because grading work you wrote yourself is not an independent assessment.
 * The route is closed to recruiters and the server refuses them as well.
 *
 * Anything written here starts as a draft and is only served to other
 * candidates after an administrator approves it.
 */
export default function QuestionBankPage() {
  const queryClient = useQueryClient();
  const [questionText, setQuestionText] = useState('');
  const [questionType, setQuestionType] = useState<QuestionType>('MCQ_SINGLE');
  const [primarySkillId, setPrimarySkillId] = useState('');
  const [difficulty, setDifficulty] = useState<Difficulty>('MEDIUM');
  const [topic, setTopic] = useState('');
  const [expectedAnswer, setExpectedAnswer] = useState('');
  const [explanation, setExplanation] = useState('');
  const [options, setOptions] = useState<QuestionOptionInput[]>(EMPTY_OPTIONS);
  const [page, setPage] = useState(0);

  const skills = useQuery({
    queryKey: ['catalog', 'skills', 'authoring'],
    queryFn: () => searchSkills({ size: 200, sort: ['name,asc'] }),
  });

  const mine = useQuery({
    queryKey: ['questions', 'mine', page],
    queryFn: () => listMyQuestions({ page, size: 10 }),
  });

  const create = useMutation({
    mutationFn: () =>
      createQuestion({
        questionText,
        questionType,
        primarySkillId,
        difficulty,
        minExperienceMonths: 0,
        aiGenerated: false,
        ...(topic ? { topic } : {}),
        ...(expectedAnswer ? { expectedAnswer } : {}),
        ...(explanation ? { explanation } : {}),
        ...(needsOptions(questionType)
          ? { options: options.filter((option) => option.text.trim() !== '') }
          : {}),
      }),
    onSuccess: () => {
      setQuestionText('');
      setExpectedAnswer('');
      setExplanation('');
      setTopic('');
      setOptions(EMPTY_OPTIONS);
      void queryClient.invalidateQueries({ queryKey: ['questions', 'mine'] });
    },
  });

  const submit = useMutation({
    mutationFn: (id: string) => submitForReview(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['questions', 'mine'] });
    },
  });

  const filledOptions = options.filter((option) => option.text.trim() !== '');
  const optionsValid =
    !needsOptions(questionType) ||
    (filledOptions.length >= 2 &&
      filledOptions.some((option) => option.correct));

  const canSubmit =
    questionText.trim().length >= 10 && primarySkillId !== '' && optionsValid;

  const failure = create.error ?? submit.error;

  function setOption(index: number, patch: Partial<QuestionOptionInput>) {
    setOptions((current) =>
      current.map((option, position) =>
        position === index ? { ...option, ...patch } : option,
      ),
    );
  }

  return (
    <section className="nrp-page nrp-stack">
      <h1>Question bank</h1>
      <p className="nrp-text-muted">
        Write a question for the shared bank. It stays a draft until you submit
        it, and an administrator reviews it before anyone is asked it.
      </p>

      {failure ? <Alert tone="error">{errorMessage(failure)}</Alert> : null}
      {create.isSuccess ? (
        <Alert tone="success">
          Saved as a draft. Submit it below when you are ready for review.
        </Alert>
      ) : null}

      <form
        className="nrp-card nrp-stack"
        onSubmit={(event) => {
          event.preventDefault();
          create.mutate();
        }}
      >
        <div className="nrp-field">
          <label htmlFor="q-text">Question</label>
          <textarea
            id="q-text"
            className="nrp-textarea"
            rows={4}
            value={questionText}
            onChange={(event) => setQuestionText(event.target.value)}
            required
            minLength={10}
          />
        </div>

        <div className="nrp-grid">
          <div className="nrp-field">
            <label htmlFor="q-type">Type</label>
            <select
              id="q-type"
              className="nrp-select"
              value={questionType}
              onChange={(event) =>
                setQuestionType(event.target.value as QuestionType)
              }
            >
              {AUTHORABLE_TYPES.map((type) => (
                <option key={type} value={type}>
                  {type.replaceAll('_', ' ').toLowerCase()}
                </option>
              ))}
            </select>
          </div>

          <div className="nrp-field">
            <label htmlFor="q-skill">Skill</label>
            <select
              id="q-skill"
              className="nrp-select"
              value={primarySkillId}
              onChange={(event) => setPrimarySkillId(event.target.value)}
              required
            >
              <option value="">Choose a skill</option>
              {(skills.data?.content ?? []).map((skill) => (
                <option key={skill.id} value={skill.id}>
                  {skill.name}
                </option>
              ))}
            </select>
          </div>

          <div className="nrp-field">
            <label htmlFor="q-difficulty">Difficulty</label>
            <select
              id="q-difficulty"
              className="nrp-select"
              value={difficulty}
              onChange={(event) => setDifficulty(event.target.value as Difficulty)}
            >
              {DIFFICULTIES.map((level) => (
                <option key={level} value={level}>
                  {level}
                </option>
              ))}
            </select>
          </div>

          <div className="nrp-field">
            <label htmlFor="q-topic">Topic</label>
            <input
              id="q-topic"
              className="nrp-input"
              value={topic}
              onChange={(event) => setTopic(event.target.value)}
              maxLength={120}
            />
          </div>
        </div>

        {needsOptions(questionType) ? (
          <fieldset className="nrp-stack">
            <legend>Answer options</legend>
            <p className="nrp-text-muted nrp-text-small">
              Fill at least two and mark the correct one. Leave the rest blank
              to use fewer.
            </p>
            {options.map((option, index) => (
              <div key={option.label} className="nrp-field">
                <label htmlFor={`option-${option.label}`}>
                  Option {option.label}
                </label>
                <input
                  id={`option-${option.label}`}
                  className="nrp-input"
                  value={option.text}
                  onChange={(event) =>
                    setOption(index, { text: event.target.value })
                  }
                  maxLength={1000}
                />
                <label className="nrp-choice">
                  <input
                    type="checkbox"
                    checked={option.correct}
                    onChange={(event) =>
                      setOption(index, { correct: event.target.checked })
                    }
                  />
                  Correct
                </label>
              </div>
            ))}
          </fieldset>
        ) : (
          <div className="nrp-field">
            <label htmlFor="q-expected">Model answer</label>
            <textarea
              id="q-expected"
              className="nrp-textarea"
              rows={3}
              value={expectedAnswer}
              onChange={(event) => setExpectedAnswer(event.target.value)}
            />
          </div>
        )}

        <div className="nrp-field">
          <label htmlFor="q-explanation">Explanation</label>
          <textarea
            id="q-explanation"
            className="nrp-textarea"
            rows={3}
            value={explanation}
            onChange={(event) => setExplanation(event.target.value)}
          />
          <p className="nrp-text-muted nrp-text-small">
            Shown after the question is answered, never before.
          </p>
        </div>

        <div className="nrp-actions">
          <button
            type="submit"
            className="nrp-button"
            disabled={create.isPending || !canSubmit}
          >
            {create.isPending ? 'Saving…' : 'Save as draft'}
          </button>
        </div>
      </form>

      <h2>My questions</h2>
      {mine.isLoading ? <Spinner label="Loading your questions" /> : null}
      {mine.isError ? <Alert tone="error">{errorMessage(mine.error)}</Alert> : null}

      {mine.data && mine.data.content.length === 0 ? (
        <Alert tone="info">You have not written a question yet.</Alert>
      ) : null}

      {mine.data && mine.data.content.length > 0 ? (
        <>
          <table className="nrp-table">
            <caption className="nrp-visually-hidden">Questions you wrote</caption>
            <thead>
              <tr>
                <th scope="col">Ref</th>
                <th scope="col">Question</th>
                <th scope="col">Status</th>
                <th scope="col">
                  <span className="nrp-visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {mine.data.content.map((question) => (
                <tr key={question.id}>
                  <th scope="row">{question.publicRef}</th>
                  <td>{question.questionText}</td>
                  <td>
                    {question.reviewStatus}
                    {question.rejectionReason ? (
                      <p className="nrp-text-muted nrp-text-small">
                        {question.rejectionReason}
                      </p>
                    ) : null}
                  </td>
                  <td>
                    {question.reviewStatus === 'DRAFT' ||
                    question.reviewStatus === 'REJECTED' ? (
                      <button
                        type="button"
                        className="nrp-button nrp-button--secondary"
                        disabled={submit.isPending}
                        onClick={() => submit.mutate(question.id)}
                      >
                        Submit for review
                      </button>
                    ) : (
                      <span className="nrp-text-muted nrp-text-small">—</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          {mine.data.totalPages > 1 ? (
            <div className="nrp-actions">
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={mine.data.first}
                onClick={() => setPage((current) => Math.max(0, current - 1))}
              >
                Previous
              </button>
              <span className="nrp-text-muted">
                Page {mine.data.page + 1} of {mine.data.totalPages}
              </span>
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={mine.data.last}
                onClick={() => setPage((current) => current + 1)}
              >
                Next
              </button>
            </div>
          ) : null}
        </>
      ) : null}
    </section>
  );
}
