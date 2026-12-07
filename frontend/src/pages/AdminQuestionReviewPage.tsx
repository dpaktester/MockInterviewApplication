import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import {
  approveQuestion,
  archiveQuestion,
  listPendingQuestions,
  rejectQuestion,
} from '../services/adminService';
import { errorMessage } from '../utils/errors';

/**
 * The question approval queue.
 *
 * A rejection must carry a reason — the author sees it, and "rejected" with
 * no explanation is not actionable. Approval and archiving take an optional
 * comment.
 */
export default function AdminQuestionReviewPage() {
  const queryClient = useQueryClient();
  const [comments, setComments] = useState<Record<string, string>>({});
  const [page, setPage] = useState(0);

  const pending = useQuery({
    queryKey: ['admin', 'questions', 'pending', page],
    queryFn: () => listPendingQuestions(page, 10),
  });

  function invalidate() {
    void queryClient.invalidateQueries({ queryKey: ['admin', 'questions'] });
    void queryClient.invalidateQueries({ queryKey: ['admin', 'stats'] });
  }

  const approve = useMutation({
    mutationFn: ({ id, comment }: { id: string; comment?: string }) =>
      approveQuestion(id, comment),
    onSuccess: invalidate,
  });

  const reject = useMutation({
    mutationFn: ({ id, comment }: { id: string; comment: string }) =>
      rejectQuestion(id, comment),
    onSuccess: invalidate,
  });

  const archive = useMutation({
    mutationFn: ({ id, comment }: { id: string; comment?: string }) =>
      archiveQuestion(id, comment),
    onSuccess: invalidate,
  });

  const busy = approve.isPending || reject.isPending || archive.isPending;
  const failure = approve.error ?? reject.error ?? archive.error;

  if (pending.isLoading) return <Spinner label="Loading the review queue" />;
  if (pending.isError) {
    return <Alert tone="error">{errorMessage(pending.error)}</Alert>;
  }

  const questions = pending.data?.content ?? [];

  return (
    <section className="nrp-page nrp-stack">
      <h1>Question review</h1>
      <p className="nrp-text-muted">
        Candidate-authored questions wait here until an administrator approves
        them. Only approved questions are ever served in an interview.
      </p>

      {failure ? <Alert tone="error">{errorMessage(failure)}</Alert> : null}

      {questions.length === 0 ? (
        <Alert tone="success">Nothing is waiting for review.</Alert>
      ) : (
        <ol className="nrp-stack">
          {questions.map((question) => {
            const comment = comments[question.id] ?? '';
            return (
              <li key={question.id} className="nrp-card nrp-stack">
                <header>
                  <h2>{question.publicRef}</h2>
                  <p className="nrp-text-muted nrp-text-small">
                    {[
                      question.questionType,
                      question.difficulty,
                      question.primarySkillName,
                      question.authorName ? `by ${question.authorName}` : null,
                    ]
                      .filter(Boolean)
                      .join(' · ')}
                  </p>
                </header>

                <p>{question.questionText}</p>

                {question.options.length > 0 ? (
                  <ul>
                    {question.options.map((option) => (
                      <li key={option.id}>
                        <strong>{option.label}.</strong> {option.text}
                        {option.correct ? ' ✓' : ''}
                      </li>
                    ))}
                  </ul>
                ) : null}

                {question.expectedAnswer ? (
                  <details>
                    <summary>Model answer</summary>
                    <pre className="nrp-pre">{question.expectedAnswer}</pre>
                  </details>
                ) : null}

                <div className="nrp-field">
                  <label htmlFor={`comment-${question.id}`}>
                    Reviewer comment
                  </label>
                  <textarea
                    id={`comment-${question.id}`}
                    className="nrp-textarea"
                    rows={2}
                    maxLength={1000}
                    value={comment}
                    onChange={(event) =>
                      setComments((current) => ({
                        ...current,
                        [question.id]: event.target.value,
                      }))
                    }
                  />
                  <p className="nrp-text-muted nrp-text-small">
                    Required to reject; optional otherwise.
                  </p>
                </div>

                <div className="nrp-actions">
                  <button
                    type="button"
                    className="nrp-button"
                    disabled={busy}
                    onClick={() =>
                      approve.mutate({
                        id: question.id,
                        ...(comment ? { comment } : {}),
                      })
                    }
                  >
                    Approve
                  </button>
                  <button
                    type="button"
                    className="nrp-button nrp-button--secondary"
                    disabled={busy || comment.trim() === ''}
                    onClick={() => reject.mutate({ id: question.id, comment })}
                  >
                    Reject
                  </button>
                  <button
                    type="button"
                    className="nrp-button nrp-button--secondary"
                    disabled={busy}
                    onClick={() =>
                      archive.mutate({
                        id: question.id,
                        ...(comment ? { comment } : {}),
                      })
                    }
                  >
                    Archive
                  </button>
                </div>
              </li>
            );
          })}
        </ol>
      )}

      {pending.data && pending.data.totalPages > 1 ? (
        <div className="nrp-actions">
          <button
            type="button"
            className="nrp-button nrp-button--secondary"
            disabled={pending.data.first}
            onClick={() => setPage((current) => Math.max(0, current - 1))}
          >
            Previous
          </button>
          <span className="nrp-text-muted">
            Page {pending.data.page + 1} of {pending.data.totalPages}
          </span>
          <button
            type="button"
            className="nrp-button nrp-button--secondary"
            disabled={pending.data.last}
            onClick={() => setPage((current) => current + 1)}
          >
            Next
          </button>
        </div>
      ) : null}
    </section>
  );
}
