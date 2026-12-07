import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { importQuestions, listImportBatches } from '../services/adminService';
import { errorMessage } from '../utils/errors';
import type { ImportReport } from '../types/api';

/**
 * Bulk import of questions with validation.
 *
 * A dry run is the default. Importing hundreds of questions is not easily
 * undone, so the safe path — see exactly what would happen, then commit — is
 * the one you get without thinking about it.
 */
export default function AdminImportPage() {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [dryRun, setDryRun] = useState(true);
  const [report, setReport] = useState<ImportReport | null>(null);

  const batches = useQuery({
    queryKey: ['admin', 'import-batches'],
    queryFn: () => listImportBatches(),
  });

  const run = useMutation({
    mutationFn: (file: File) => importQuestions(file, dryRun),
    onSuccess: (result) => {
      setReport(result);
      void queryClient.invalidateQueries({ queryKey: ['admin', 'import-batches'] });
      void queryClient.invalidateQueries({ queryKey: ['admin', 'questions'] });
    },
  });

  return (
    <section className="nrp-page nrp-stack">
      <h1>Bulk import</h1>
      <p className="nrp-text-muted">
        Upload a CSV or JSON file of questions. Duplicates are detected by
        normalised text, so re-importing a file does not create second copies.
      </p>

      {run.error ? <Alert tone="error">{errorMessage(run.error)}</Alert> : null}

      <form
        className="nrp-card nrp-stack"
        onSubmit={(event) => {
          event.preventDefault();
          if (file) run.mutate(file);
        }}
      >
        <div className="nrp-field">
          <label htmlFor="import-file">Question file</label>
          <input
            id="import-file"
            className="nrp-input"
            type="file"
            accept=".csv,.json,text/csv,application/json"
            onChange={(event) => setFile(event.target.files?.[0] ?? null)}
          />
        </div>
        <label className="nrp-choice">
          <input
            type="checkbox"
            checked={dryRun}
            onChange={(event) => setDryRun(event.target.checked)}
          />
          Validate only — do not save anything
        </label>
        <div className="nrp-actions">
          <button type="submit" className="nrp-button" disabled={run.isPending || !file}>
            {run.isPending
              ? 'Processing…'
              : dryRun
                ? 'Validate the file'
                : 'Import for real'}
          </button>
        </div>
      </form>

      {report ? (
        <div className="nrp-card nrp-stack">
          <h2>{report.dryRun ? 'Validation result' : 'Import result'}</h2>
          <ul className="nrp-stats">
            <li>
              <span className="nrp-stats__value">{report.totalRows}</span>
              <span className="nrp-stats__label">Rows read</span>
            </li>
            <li>
              <span className="nrp-stats__value">{report.importedCount}</span>
              <span className="nrp-stats__label">
                {report.dryRun ? 'Would import' : 'Imported'}
              </span>
            </li>
            <li>
              <span className="nrp-stats__value">{report.duplicateCount}</span>
              <span className="nrp-stats__label">Duplicates skipped</span>
            </li>
            <li>
              <span className="nrp-stats__value">{report.failedCount}</span>
              <span className="nrp-stats__label">Rejected</span>
            </li>
          </ul>

          {report.dryRun && report.failedCount === 0 ? (
            <Alert tone="success">
              The file is valid. Clear the validate-only box and run it again
              to import.
            </Alert>
          ) : null}

          {report.errors.length > 0 ? (
            <table className="nrp-table">
              <caption className="nrp-visually-hidden">Rejected rows</caption>
              <thead>
                <tr>
                  <th scope="col">Row</th>
                  <th scope="col">Field</th>
                  <th scope="col">Problem</th>
                </tr>
              </thead>
              <tbody>
                {report.errors.map((error) => (
                  <tr key={`${error.rowNumber}-${error.errorCode}`}>
                    <th scope="row">{error.rowNumber}</th>
                    <td>{error.fieldName ?? '—'}</td>
                    <td>{error.message}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : null}
        </div>
      ) : null}

      <h2>Previous batches</h2>
      {batches.isLoading ? <Spinner label="Loading import history" /> : null}
      {batches.data && batches.data.length === 0 ? (
        <Alert tone="info">Nothing has been imported yet.</Alert>
      ) : null}
      {batches.data && batches.data.length > 0 ? (
        <table className="nrp-table">
          <caption className="nrp-visually-hidden">Import history</caption>
          <thead>
            <tr>
              <th scope="col">File</th>
              <th scope="col">When</th>
              <th scope="col">Mode</th>
              <th scope="col">Status</th>
              <th scope="col">Imported</th>
              <th scope="col">Rejected</th>
            </tr>
          </thead>
          <tbody>
            {batches.data.map((batch) => (
              <tr key={batch.batchId}>
                <th scope="row">{batch.filename}</th>
                <td>{new Date(batch.createdAt).toLocaleString()}</td>
                <td>{batch.dryRun ? 'Validation' : 'Import'}</td>
                <td>{batch.status}</td>
                <td>{batch.importedCount}</td>
                <td>{batch.failedCount}</td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : null}
    </section>
  );
}
