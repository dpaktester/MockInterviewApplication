import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import Alert from '../components/Alert';
import { MIN_PASSWORD_LENGTH, resetPassword } from '../services/authService';
import { errorMessage } from '../utils/errors';

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const token = searchParams.get('token') ?? '';

  const [password, setPassword] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [mismatch, setMismatch] = useState(false);

  if (!token) {
    return (
      <div className="nrp-page nrp-page--narrow nrp-stack">
        <h1>Reset your password</h1>
        <Alert tone="error" title="This link is incomplete">
          The reset link is missing its token. Request a new one from the{' '}
          <Link to="/forgot-password">forgotten password page</Link>.
        </Alert>
      </div>
    );
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (password !== confirmation) {
      setMismatch(true);
      return;
    }
    setMismatch(false);
    setSubmitting(true);
    setError(null);
    try {
      await resetPassword(token, password);
      navigate('/login?reset=1', { replace: true });
    } catch (caught) {
      setError(caught);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="nrp-page nrp-page--narrow nrp-stack">
      <h1>Choose a new password</h1>
      {error ? (
        <Alert tone="error" title="Could not reset your password">
          {errorMessage(error)}
        </Alert>
      ) : null}
      <form className="nrp-stack" onSubmit={handleSubmit} noValidate>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="reset-password">
            New password
          </label>
          <input
            id="reset-password"
            className="nrp-input"
            type="password"
            required
            minLength={MIN_PASSWORD_LENGTH}
            maxLength={200}
            autoComplete="new-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
          />
        </div>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="reset-confirm">
            Confirm new password
          </label>
          <input
            id="reset-confirm"
            className="nrp-input"
            type="password"
            required
            autoComplete="new-password"
            value={confirmation}
            onChange={(event) => setConfirmation(event.target.value)}
            aria-invalid={mismatch ? true : undefined}
          />
          {mismatch ? (
            <p className="nrp-field__error">The two passwords do not match.</p>
          ) : null}
        </div>
        <button className="nrp-button" type="submit" disabled={submitting}>
          {submitting ? 'Saving…' : 'Set new password'}
        </button>
      </form>
    </div>
  );
}
