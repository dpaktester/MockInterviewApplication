import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import Alert from '../components/Alert';
import { useAuth } from '../contexts/AuthContext';
import { errorMessage, fieldErrors } from '../utils/errors';

interface LocationState {
  from?: string;
}

export default function LoginPage() {
  const { signIn } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const fields = fieldErrors(error);
  const expired = searchParams.get('expired') === '1';
  const destination = (location.state as LocationState | null)?.from ?? '/dashboard';

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await signIn(email.trim(), password);
      navigate(destination, { replace: true });
    } catch (caught) {
      setError(caught);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="nrp-page nrp-page--narrow nrp-stack">
      <h1>Sign in</h1>
      {expired ? (
        <Alert tone="warning">Your session expired. Sign in to continue.</Alert>
      ) : null}
      {error ? (
        <Alert tone="error" title="Could not sign you in">
          {errorMessage(error)}
        </Alert>
      ) : null}
      <form className="nrp-stack" onSubmit={handleSubmit} noValidate>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="login-email">
            Email address
          </label>
          <input
            id="login-email"
            className="nrp-input"
            type="email"
            autoComplete="username"
            required
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            aria-invalid={fields.email ? true : undefined}
            aria-describedby={fields.email ? 'login-email-error' : undefined}
          />
          {fields.email ? (
            <p className="nrp-field__error" id="login-email-error">
              {fields.email}
            </p>
          ) : null}
        </div>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="login-password">
            Password
          </label>
          <input
            id="login-password"
            className="nrp-input"
            type="password"
            autoComplete="current-password"
            required
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            aria-invalid={fields.password ? true : undefined}
          />
        </div>
        <button className="nrp-button" type="submit" disabled={submitting}>
          {submitting ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
      <p>
        <Link to="/forgot-password">Forgotten your password?</Link>
      </p>
      <p>
        No account yet? <Link to="/register">Create one</Link>.
      </p>
    </div>
  );
}
