import { useState } from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import {
  createUser,
  disableUser,
  listUsers,
  updateUser,
} from '../services/adminService';
import { errorMessage } from '../utils/errors';
import type { RoleCode, UserStatus } from '../types/api';

const ROLES: RoleCode[] = [
  'ROLE_CANDIDATE',
  'ROLE_RECRUITER',
  'ROLE_ADMIN',
  'ROLE_ORG_MANAGER',
];

const STATUSES: UserStatus[] = [
  'ACTIVE',
  'DISABLED',
  'LOCKED',
  'PENDING_VERIFICATION',
];

/** User administration: search, create, change roles, disable. */
export default function AdminUsersPage() {
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');
  const [newRoles, setNewRoles] = useState<RoleCode[]>(['ROLE_CANDIDATE']);

  const users = useQuery({
    queryKey: ['admin', 'users', search, page],
    queryFn: () =>
      listUsers({
        page,
        size: 20,
        sort: ['createdAt,desc'],
        ...(search ? { search } : {}),
      }),
    placeholderData: keepPreviousData,
  });

  function invalidate() {
    void queryClient.invalidateQueries({ queryKey: ['admin', 'users'] });
  }

  const create = useMutation({
    mutationFn: () => createUser({ email, fullName, roles: newRoles }),
    onSuccess: () => {
      setEmail('');
      setFullName('');
      setNewRoles(['ROLE_CANDIDATE']);
      invalidate();
    },
  });

  const changeStatus = useMutation({
    mutationFn: ({ id, status }: { id: string; status: UserStatus }) =>
      updateUser(id, { status }),
    onSuccess: invalidate,
  });

  const disable = useMutation({
    mutationFn: (id: string) => disableUser(id),
    onSuccess: invalidate,
  });

  const failure = create.error ?? changeStatus.error ?? disable.error;

  return (
    <section className="nrp-page nrp-stack">
      <h1>Users</h1>

      {failure ? <Alert tone="error">{errorMessage(failure)}</Alert> : null}

      <form
        className="nrp-card nrp-stack"
        onSubmit={(event) => {
          event.preventDefault();
          create.mutate();
        }}
      >
        <h2>Invite a user</h2>
        <p className="nrp-text-muted nrp-text-small">
          No password is set here. The account is created and the user sets
          their own credential through the reset flow.
        </p>
        <div className="nrp-field">
          <label htmlFor="new-email">Email</label>
          <input
            id="new-email"
            className="nrp-input"
            type="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            required
          />
        </div>
        <div className="nrp-field">
          <label htmlFor="new-name">Full name</label>
          <input
            id="new-name"
            className="nrp-input"
            value={fullName}
            onChange={(event) => setFullName(event.target.value)}
            required
            minLength={2}
          />
        </div>
        <fieldset className="nrp-field">
          <legend>Roles</legend>
          {ROLES.map((role) => (
            <label key={role} className="nrp-choice">
              <input
                type="checkbox"
                checked={newRoles.includes(role)}
                onChange={(event) =>
                  setNewRoles((current) =>
                    event.target.checked
                      ? [...current, role]
                      : current.filter((value) => value !== role),
                  )
                }
              />
              {role}
            </label>
          ))}
        </fieldset>
        <div className="nrp-actions">
          <button
            type="submit"
            className="nrp-button"
            disabled={create.isPending || newRoles.length === 0}
          >
            {create.isPending ? 'Creating…' : 'Create the account'}
          </button>
        </div>
      </form>

      <div className="nrp-field">
        <label htmlFor="user-search">Search</label>
        <input
          id="user-search"
          className="nrp-input"
          value={search}
          onChange={(event) => {
            setSearch(event.target.value);
            setPage(0);
          }}
          placeholder="Name or email"
        />
      </div>

      {users.isLoading ? <Spinner label="Loading users" /> : null}
      {users.isError ? <Alert tone="error">{errorMessage(users.error)}</Alert> : null}

      {users.data ? (
        <>
          <table className="nrp-table">
            <caption className="nrp-visually-hidden">Platform users</caption>
            <thead>
              <tr>
                <th scope="col">Name</th>
                <th scope="col">Email</th>
                <th scope="col">Roles</th>
                <th scope="col">Status</th>
                <th scope="col">
                  <span className="nrp-visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {users.data.content.map((user) => (
                <tr key={user.id}>
                  <th scope="row">{user.fullName}</th>
                  <td>{user.email}</td>
                  <td>{user.roles.join(', ')}</td>
                  <td>
                    <label
                      className="nrp-visually-hidden"
                      htmlFor={`status-${user.id}`}
                    >
                      Status for {user.email}
                    </label>
                    <select
                      id={`status-${user.id}`}
                      className="nrp-select"
                      value={user.status}
                      onChange={(event) =>
                        changeStatus.mutate({
                          id: user.id,
                          status: event.target.value as UserStatus,
                        })
                      }
                    >
                      {STATUSES.map((status) => (
                        <option key={status} value={status}>
                          {status}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <button
                      type="button"
                      className="nrp-button nrp-button--secondary"
                      disabled={user.status === 'DISABLED' || disable.isPending}
                      onClick={() => disable.mutate(user.id)}
                    >
                      Disable
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          <div className="nrp-actions">
            <button
              type="button"
              className="nrp-button nrp-button--secondary"
              disabled={users.data.first}
              onClick={() => setPage((current) => Math.max(0, current - 1))}
            >
              Previous
            </button>
            <span className="nrp-text-muted">
              Page {users.data.page + 1} of {Math.max(1, users.data.totalPages)}
            </span>
            <button
              type="button"
              className="nrp-button nrp-button--secondary"
              disabled={users.data.last}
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
