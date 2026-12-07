import { useState } from 'react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { listAuditEventTypes, listAuditEvents } from '../services/adminService';
import { errorMessage } from '../utils/errors';

const PAGE_SIZE = 25;

/**
 * The audit log.
 *
 * Details are redacted server-side before storage, so nothing shown here can
 * leak a password or an answer key however a caller framed the request.
 */
export default function AdminAuditPage() {
  const [eventType, setEventType] = useState('');
  const [page, setPage] = useState(0);

  const types = useQuery({
    queryKey: ['admin', 'audit-types'],
    queryFn: listAuditEventTypes,
  });

  const events = useQuery({
    queryKey: ['admin', 'audit', eventType, page],
    queryFn: () =>
      listAuditEvents({
        page,
        size: PAGE_SIZE,
        sort: ['createdAt,desc'],
        ...(eventType ? { eventType } : {}),
      }),
    placeholderData: keepPreviousData,
  });

  return (
    <section className="nrp-page nrp-stack">
      <h1>Audit log</h1>

      <div className="nrp-field">
        <label htmlFor="audit-type">Event type</label>
        <select
          id="audit-type"
          className="nrp-select"
          value={eventType}
          onChange={(event) => {
            setEventType(event.target.value);
            setPage(0);
          }}
        >
          <option value="">All event types</option>
          {(types.data ?? []).map((value) => (
            <option key={value} value={value}>
              {value}
            </option>
          ))}
        </select>
      </div>

      {events.isLoading ? <Spinner label="Loading the audit log" /> : null}
      {events.isError ? (
        <Alert tone="error">{errorMessage(events.error)}</Alert>
      ) : null}

      {events.data ? (
        events.data.content.length === 0 ? (
          <Alert tone="info">No audit events match this filter.</Alert>
        ) : (
          <>
            <table className="nrp-table">
              <caption className="nrp-visually-hidden">Recorded events</caption>
              <thead>
                <tr>
                  <th scope="col">When</th>
                  <th scope="col">Event</th>
                  <th scope="col">Actor</th>
                  <th scope="col">Resource</th>
                  <th scope="col">Outcome</th>
                </tr>
              </thead>
              <tbody>
                {events.data.content.map((event) => (
                  <tr key={event.id}>
                    <td>{new Date(event.createdAt).toLocaleString()}</td>
                    <th scope="row">{event.eventType}</th>
                    <td>{event.actorEmail ?? 'system'}</td>
                    <td>
                      {event.resourceType ?? '—'}
                      {event.resourceId ? (
                        <span className="nrp-text-muted nrp-text-small">
                          {' '}
                          {event.resourceId}
                        </span>
                      ) : null}
                    </td>
                    <td>{event.outcome ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>

            <div className="nrp-actions">
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={events.data.first}
                onClick={() => setPage((current) => Math.max(0, current - 1))}
              >
                Previous
              </button>
              <span className="nrp-text-muted">
                Page {events.data.page + 1} of{' '}
                {Math.max(1, events.data.totalPages)}
              </span>
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                disabled={events.data.last}
                onClick={() => setPage((current) => current + 1)}
              >
                Next
              </button>
            </div>
          </>
        )
      ) : null}
    </section>
  );
}
