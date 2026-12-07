import { useState } from 'react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { searchQuestions } from '../services/adminService';
import { searchSkills } from '../services/catalogService';
import { errorMessage } from '../utils/errors';
import type { Difficulty, ReviewStatus } from '../types/api';

const STATUSES: ReviewStatus[] = [
  'DRAFT',
  'PENDING_REVIEW',
  'APPROVED',
  'REJECTED',
  'ARCHIVED',
];

const DIFFICULTIES: Difficulty[] = ['EASY', 'MEDIUM', 'HARD', 'EXPERT'];

async function loadAllSkills() {
  const firstPage = await searchSkills({
    page: 0,
    size: 100,
    activeOnly: false,
    sort: ['name,asc'],
  });
  const remaining = await Promise.all(
    Array.from({ length: Math.max(0, firstPage.totalPages - 1) }, (_, index) =>
      searchSkills({
        page: index + 1,
        size: 100,
        activeOnly: false,
        sort: ['name,asc'],
      }),
    ),
  );
  return [firstPage, ...remaining].flatMap((result) => result.content);
}

/** Browse and filter the whole question bank. */
export default function AdminQuestionBankPage() {
  const [search, setSearch] = useState('');
  const [reviewStatus, setReviewStatus] = useState<ReviewStatus | ''>('');
  const [difficulty, setDifficulty] = useState<Difficulty | ''>('');
  const [skillId, setSkillId] = useState('');
  const [page, setPage] = useState(0);

  const skills = useQuery({
    queryKey: ['catalog', 'skills', 'filter'],
    queryFn: loadAllSkills,
  });

  const questions = useQuery({
    queryKey: ['admin', 'questions', search, reviewStatus, difficulty, skillId, page],
    queryFn: () =>
      searchQuestions({
        page,
        size: 20,
        activeOnly: false,
        ...(search ? { search } : {}),
        ...(reviewStatus ? { reviewStatus } : {}),
        ...(difficulty ? { difficulty } : {}),
        ...(skillId ? { skillId } : {}),
      }),
    placeholderData: keepPreviousData,
  });

  function reset<T>(setter: (value: T) => void) {
    return (value: T) => {
      setter(value);
      setPage(0);
    };
  }

  return (
    <section className="nrp-page nrp-stack">
      <div className="nrp-page-header">
        <h1>Question bank</h1>
        <div className="nrp-actions">
          <Link className="nrp-button nrp-button--secondary" to="/admin/import">
            Bulk import
          </Link>
          <Link
            className="nrp-button nrp-button--secondary"
            to="/admin/questions/review"
          >
            Review queue
          </Link>
        </div>
      </div>

      <div className="nrp-grid">
        <div className="nrp-field">
          <label htmlFor="bank-search">Search</label>
          <input
            id="bank-search"
            className="nrp-input"
            value={search}
            onChange={(event) => reset(setSearch)(event.target.value)}
          />
        </div>
        <div className="nrp-field">
          <label htmlFor="bank-status">Review status</label>
          <select
            id="bank-status"
            className="nrp-select"
            value={reviewStatus}
            onChange={(event) =>
              reset(setReviewStatus)(event.target.value as ReviewStatus | '')
            }
          >
            <option value="">Any status</option>
            {STATUSES.map((status) => (
              <option key={status} value={status}>
                {status}
              </option>
            ))}
          </select>
        </div>
        <div className="nrp-field">
          <label htmlFor="bank-difficulty">Difficulty</label>
          <select
            id="bank-difficulty"
            className="nrp-select"
            value={difficulty}
            onChange={(event) =>
              reset(setDifficulty)(event.target.value as Difficulty | '')
            }
          >
            <option value="">Any difficulty</option>
            {DIFFICULTIES.map((level) => (
              <option key={level} value={level}>
                {level}
              </option>
            ))}
          </select>
        </div>
        <div className="nrp-field">
          <label htmlFor="bank-skill">Skill</label>
          <select
            id="bank-skill"
            className="nrp-select"
            value={skillId}
            onChange={(event) => reset(setSkillId)(event.target.value)}
          >
            <option value="">Any skill</option>
            {(skills.data ?? []).map((skill) => (
              <option key={skill.id} value={skill.id}>
                {skill.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      {questions.isLoading ? <Spinner label="Loading questions" /> : null}
      {questions.isError ? (
        <Alert tone="error">{errorMessage(questions.error)}</Alert>
      ) : null}

      {questions.data && questions.data.content.length === 0 ? (
        <Alert tone="info">No questions match these filters.</Alert>
      ) : null}

      {questions.data && questions.data.content.length > 0 ? (
        <>
          <p className="nrp-text-muted">
            {questions.data.totalElements} matching questions.
          </p>
          <table className="nrp-table">
            <caption className="nrp-visually-hidden">Questions</caption>
            <thead>
              <tr>
                <th scope="col">Ref</th>
                <th scope="col">Question</th>
                <th scope="col">Skill</th>
                <th scope="col">Difficulty</th>
                <th scope="col">Status</th>
              </tr>
            </thead>
            <tbody>
              {questions.data.content.map((question) => (
                <tr key={question.id}>
                  <th scope="row">{question.publicRef}</th>
                  <td>{question.questionText}</td>
                  <td>{question.primarySkillName}</td>
                  <td>{question.difficulty}</td>
                  <td>{question.reviewStatus}</td>
                </tr>
              ))}
            </tbody>
          </table>

          <div className="nrp-actions">
            <button
              type="button"
              className="nrp-button nrp-button--secondary"
              disabled={questions.data.first}
              onClick={() => setPage((current) => Math.max(0, current - 1))}
            >
              Previous
            </button>
            <span className="nrp-text-muted">
              Page {questions.data.page + 1} of{' '}
              {Math.max(1, questions.data.totalPages)}
            </span>
            <button
              type="button"
              className="nrp-button nrp-button--secondary"
              disabled={questions.data.last}
              onClick={() => setPage((current) => current + 1)}
            >
              Next
            </button>
          </div>
        </>
      ) : null}
    </section>
  );
}
