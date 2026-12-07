import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import {
  createJobDescription,
  deleteJobDescription,
  getJobDescription,
  listJobDescriptions,
} from '../services/documentService';
import { errorMessage } from '../utils/errors';

/**
 * Job description management and the parsing review.
 *
 * Both personas use this screen: a candidate pastes the advert they are
 * targeting, a recruiter maintains the postings they interview against. The
 * server decides what each may see, so the page does not branch on role.
 */
export default function JobDescriptionPage() {
  const queryClient = useQueryClient();
  const [title, setTitle] = useState('');
  const [company, setCompany] = useState('');
  const [rawText, setRawText] = useState('');
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [page, setPage] = useState(0);

  const list = useQuery({
    queryKey: ['job-descriptions', page],
    queryFn: () => listJobDescriptions({ page, size: 10 }),
  });

  const detail = useQuery({
    queryKey: ['job-descriptions', 'detail', selectedId],
    queryFn: () => getJobDescription(selectedId!),
    enabled: selectedId != null,
  });

  const create = useMutation({
    mutationFn: () =>
      createJobDescription({
        title,
        rawText,
        ...(company ? { company } : {}),
      }),
    onSuccess: (created) => {
      setTitle('');
      setCompany('');
      setRawText('');
      setSelectedId(created.id);
      void queryClient.invalidateQueries({ queryKey: ['job-descriptions'] });
    },
  });

  const remove = useMutation({
    mutationFn: (id: string) => deleteJobDescription(id),
    onSuccess: (_result, id) => {
      if (selectedId === id) setSelectedId(null);
      void queryClient.invalidateQueries({ queryKey: ['job-descriptions'] });
    },
  });

  const failure = create.error ?? remove.error;

  return (
    <section className="nrp-page nrp-stack">
      <h1>Job descriptions</h1>
      <p className="nrp-text-muted">
        Paste a job advert and the parser extracts the skills it asks for, so
        an interview can be aimed at the role you actually want.
      </p>

      {failure ? <Alert tone="error">{errorMessage(failure)}</Alert> : null}

      <form
        className="nrp-card nrp-stack"
        onSubmit={(event) => {
          event.preventDefault();
          create.mutate();
        }}
      >
        <h2>Add a job description</h2>
        <div className="nrp-field">
          <label htmlFor="jd-title">Title</label>
          <input
            id="jd-title"
            className="nrp-input"
            value={title}
            onChange={(event) => setTitle(event.target.value)}
            maxLength={250}
            required
          />
        </div>
        <div className="nrp-field">
          <label htmlFor="jd-company">Company</label>
          <input
            id="jd-company"
            className="nrp-input"
            value={company}
            onChange={(event) => setCompany(event.target.value)}
            maxLength={200}
          />
        </div>
        <div className="nrp-field">
          <label htmlFor="jd-text">Description text</label>
          <textarea
            id="jd-text"
            className="nrp-textarea"
            rows={8}
            value={rawText}
            onChange={(event) => setRawText(event.target.value)}
            maxLength={100000}
            required
          />
        </div>
        <div className="nrp-actions">
          <button
            type="submit"
            className="nrp-button"
            disabled={create.isPending || rawText.trim() === ''}
          >
            {create.isPending ? 'Saving…' : 'Save and parse'}
          </button>
        </div>
      </form>

      {list.isLoading ? <Spinner label="Loading job descriptions" /> : null}
      {list.isError ? <Alert tone="error">{errorMessage(list.error)}</Alert> : null}

      {list.data && list.data.content.length === 0 ? (
        <Alert tone="info">No job descriptions yet.</Alert>
      ) : null}

      {list.data && list.data.content.length > 0 ? (
        <>
          <table className="nrp-table">
            <caption className="nrp-visually-hidden">Saved job descriptions</caption>
            <thead>
              <tr>
                <th scope="col">Title</th>
                <th scope="col">Company</th>
                <th scope="col">Source</th>
                <th scope="col">Parsing</th>
                <th scope="col">
                  <span className="nrp-visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {list.data.content.map((jd) => (
                <tr key={jd.id}>
                  <th scope="row">{jd.title}</th>
                  <td>{jd.company ?? '—'}</td>
                  <td>{jd.sourceType}</td>
                  <td>{jd.parseStatus}</td>
                  <td className="nrp-actions">
                    <button
                      type="button"
                      className="nrp-button nrp-button--secondary"
                      onClick={() => setSelectedId(jd.id)}
                    >
                      Open
                    </button>
                    {jd.owned ? (
                      <button
                        type="button"
                        className="nrp-button nrp-button--secondary"
                        disabled={remove.isPending}
                        onClick={() => remove.mutate(jd.id)}
                      >
                        Delete
                      </button>
                    ) : null}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          {list.data.totalPages > 1 ? (
            <div className="nrp-actions">
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={list.data.first}
                onClick={() => setPage((current) => Math.max(0, current - 1))}
              >
                Previous
              </button>
              <span className="nrp-text-muted">
                Page {list.data.page + 1} of {list.data.totalPages}
              </span>
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={list.data.last}
                onClick={() => setPage((current) => current + 1)}
              >
                Next
              </button>
            </div>
          ) : null}
        </>
      ) : null}

      {selectedId && detail.isLoading ? <Spinner label="Loading" /> : null}

      {detail.data ? (
        <div className="nrp-card nrp-stack">
          <h2>{detail.data.title}</h2>
          <p className="nrp-text-muted nrp-text-small">
            {[
              detail.data.company,
              detail.data.jobRoleTitle
                ? `matched to ${detail.data.jobRoleTitle}`
                : 'no role matched',
            ]
              .filter(Boolean)
              .join(' · ')}
          </p>

          <h3>Skills found</h3>
          {(detail.data.skills ?? []).length === 0 ? (
            <p className="nrp-text-muted">No skills were recognised.</p>
          ) : (
            <table className="nrp-table">
              <caption className="nrp-visually-hidden">
                Skills extracted from this description
              </caption>
              <thead>
                <tr>
                  <th scope="col">Skill</th>
                  <th scope="col">Importance</th>
                  <th scope="col">Confidence</th>
                </tr>
              </thead>
              <tbody>
                {(detail.data.skills ?? []).map((skill) => (
                  <tr key={skill.id}>
                    <th scope="row">{skill.skillName ?? skill.rawLabel}</th>
                    <td>{skill.importance}</td>
                    <td>{skill.confidence}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <details>
            <summary>Original text</summary>
            <pre className="nrp-pre">{detail.data.rawText}</pre>
          </details>
        </div>
      ) : null}
    </section>
  );
}
