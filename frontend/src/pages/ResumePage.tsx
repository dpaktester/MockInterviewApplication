import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import {
  confirmResumeSkills,
  deleteResume,
  getResume,
  listResumes,
  uploadResume,
} from '../services/documentService';
import { errorMessage } from '../utils/errors';

/**
 * Resume upload and the parsing review step.
 *
 * The parser proposes skills; it does not apply them. Each proposal is shown
 * with the snippet that produced it so the candidate can judge it, and a
 * proposal left untouched stays pending rather than defaulting to accepted.
 */
export default function ResumePage() {
  const queryClient = useQueryClient();
  const fileInput = useRef<HTMLInputElement>(null);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [confirmed, setConfirmed] = useState<Set<string>>(new Set());
  const [rejected, setRejected] = useState<Set<string>>(new Set());

  const resumes = useQuery({ queryKey: ['resumes'], queryFn: listResumes });

  const detail = useQuery({
    queryKey: ['resumes', selectedId],
    queryFn: () => getResume(selectedId!),
    enabled: selectedId != null,
  });

  const upload = useMutation({
    mutationFn: (file: File) => uploadResume(file),
    onSuccess: (resume) => {
      setSelectedId(resume.id);
      setConfirmed(new Set());
      setRejected(new Set());
      if (fileInput.current) fileInput.current.value = '';
      void queryClient.invalidateQueries({ queryKey: ['resumes'] });
    },
  });

  const confirm = useMutation({
    mutationFn: () =>
      confirmResumeSkills(selectedId!, {
        confirmedIds: [...confirmed],
        rejectedIds: [...rejected],
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['resumes'] });
      void queryClient.invalidateQueries({ queryKey: ['candidate'] });
    },
  });

  const remove = useMutation({
    mutationFn: (id: string) => deleteResume(id),
    onSuccess: (_result, id) => {
      if (selectedId === id) setSelectedId(null);
      void queryClient.invalidateQueries({ queryKey: ['resumes'] });
    },
  });

  function toggle(
    set: Set<string>,
    other: Set<string>,
    id: string,
    apply: (next: Set<string>) => void,
    applyOther: (next: Set<string>) => void,
  ) {
    const next = new Set(set);
    if (next.has(id)) next.delete(id);
    else next.add(id);
    apply(next);
    if (other.has(id)) {
      const cleared = new Set(other);
      cleared.delete(id);
      applyOther(cleared);
    }
  }

  const skills = detail.data?.skills ?? [];
  const failure = upload.error ?? confirm.error ?? remove.error;

  return (
    <section className="nrp-page nrp-stack">
      <h1>Resume</h1>
      <p className="nrp-text-muted">
        Upload a PDF, DOCX or plain-text resume. Nothing is added to your
        profile until you confirm it below.
      </p>

      {failure ? <Alert tone="error">{errorMessage(failure)}</Alert> : null}

      <form
        className="nrp-card nrp-stack"
        onSubmit={(event) => {
          event.preventDefault();
          const file = fileInput.current?.files?.[0];
          if (file) upload.mutate(file);
        }}
      >
        <div className="nrp-field">
          <label htmlFor="resume-file">Resume file</label>
          <input
            id="resume-file"
            ref={fileInput}
            className="nrp-input"
            type="file"
            accept=".pdf,.docx,.txt,application/pdf,text/plain"
            required
          />
          <p className="nrp-text-muted nrp-text-small">
            Maximum 5 MB. Scanned images cannot be parsed.
          </p>
        </div>
        <div className="nrp-actions">
          <button type="submit" className="nrp-button" disabled={upload.isPending}>
            {upload.isPending ? 'Uploading…' : 'Upload'}
          </button>
        </div>
      </form>

      {resumes.isLoading ? <Spinner label="Loading your resumes" /> : null}
      {resumes.isError ? (
        <Alert tone="error">{errorMessage(resumes.error)}</Alert>
      ) : null}

      {resumes.data && resumes.data.length === 0 ? (
        <Alert tone="info">You have not uploaded a resume yet.</Alert>
      ) : null}

      {resumes.data && resumes.data.length > 0 ? (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">Uploaded resumes</caption>
          <thead>
            <tr>
              <th scope="col">File</th>
              <th scope="col">Uploaded</th>
              <th scope="col">Parsing</th>
              <th scope="col">Experience found</th>
              <th scope="col">
                <span className="nrp-visually-hidden">Actions</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {resumes.data.map((resume) => (
              <tr key={resume.id}>
                <th scope="row">{resume.originalFilename}</th>
                <td>{new Date(resume.uploadedAt).toLocaleDateString()}</td>
                <td>{resume.parseStatus}</td>
                <td>
                  {resume.detectedExperienceMonths == null
                    ? '—'
                    : `${Math.floor(resume.detectedExperienceMonths / 12)}y ${
                        resume.detectedExperienceMonths % 12
                      }m`}
                </td>
                <td className="nrp-actions">
                  <button
                    type="button"
                    className="nrp-button nrp-button--secondary"
                    onClick={() => {
                      setSelectedId(resume.id);
                      setConfirmed(new Set());
                      setRejected(new Set());
                    }}
                  >
                    Review
                  </button>
                  <button
                    type="button"
                    className="nrp-button nrp-button--secondary"
                    onClick={() => remove.mutate(resume.id)}
                    disabled={remove.isPending}
                  >
                    Delete
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : null}

      {selectedId && detail.isLoading ? (
        <Spinner label="Loading the parsing result" />
      ) : null}

      {detail.data ? (
        <div className="nrp-card nrp-stack">
          <h2>Parsing review</h2>

          {detail.data.parseStatus === 'FAILED' ||
          detail.data.parseStatus === 'UNSUPPORTED' ? (
            <Alert tone="warning" title="This file could not be parsed">
              {detail.data.parseError ??
                'Try a text-based PDF or DOCX rather than a scan.'}
            </Alert>
          ) : null}

          {skills.length === 0 ? (
            <p className="nrp-text-muted">
              No skills were recognised. You can still add them by hand on your
              profile.
            </p>
          ) : (
            <>
              <ul className="nrp-checklist">
                {skills.map((skill) => (
                  <li key={skill.id}>
                    <strong>{skill.skillName ?? skill.rawLabel}</strong>{' '}
                    <span className="nrp-text-muted nrp-text-small">
                      confidence {skill.confidence}
                      {skill.confirmed ? ' · already confirmed' : ''}
                      {skill.rejected ? ' · already rejected' : ''}
                    </span>
                    {skill.evidenceSnippet ? (
                      <p className="nrp-text-muted nrp-text-small">
                        “{skill.evidenceSnippet}”
                      </p>
                    ) : null}
                    <label className="nrp-choice">
                      <input
                        type="checkbox"
                        checked={confirmed.has(skill.id)}
                        onChange={() =>
                          toggle(confirmed, rejected, skill.id, setConfirmed, setRejected)
                        }
                      />
                      Add to my profile
                    </label>
                    <label className="nrp-choice">
                      <input
                        type="checkbox"
                        checked={rejected.has(skill.id)}
                        onChange={() =>
                          toggle(rejected, confirmed, skill.id, setRejected, setConfirmed)
                        }
                      />
                      Not mine
                    </label>
                  </li>
                ))}
              </ul>

              <div className="nrp-actions">
                <button
                  type="button"
                  className="nrp-button"
                  disabled={
                    confirm.isPending ||
                    (confirmed.size === 0 && rejected.size === 0)
                  }
                  onClick={() => confirm.mutate()}
                >
                  {confirm.isPending ? 'Saving…' : 'Save these decisions'}
                </button>
              </div>
              {confirm.isSuccess ? (
                <Alert tone="success">Your profile has been updated.</Alert>
              ) : null}
            </>
          )}
        </div>
      ) : null}
    </section>
  );
}
