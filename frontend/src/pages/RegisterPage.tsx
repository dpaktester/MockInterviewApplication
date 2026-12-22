import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Alert from '../components/Alert';
import { useAuth } from '../hooks/useAuth';
import { MIN_PASSWORD_LENGTH } from '../services/authService';
import { errorMessage, fieldErrors } from '../utils/errors';

/**
 * Self-registration creates a candidate account. Recruiter, organization
 * manager and administrator accounts are provisioned by an administrator, so
 * there is deliberately no role selector here: letting the client pick its
 * own role would be a privilege-escalation hole even though the server
 * ignores the field.
 */
export default function RegisterPage() {
  const { signUp } = useAuth();
  const navigate = useNavigate();

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [mismatch, setMismatch] = useState(false);

  const fields = fieldErrors(error);
  const tooShort = password.length > 0 && password.length < MIN_PASSWORD_LENGTH;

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
      await signUp({ email: email.trim(), fullName: fullName.trim(), password });
      navigate('/profile', { replace: true });
    } catch (caught) {
      setError(caught);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="nrp-page nrp-page--narrow nrp-stack">
      <h1>Create your account</h1>
      {error ? (
        <Alert tone="error" title="Could not create your account">
          {errorMessage(error)}
        </Alert>
      ) : null}
      <form className="nrp-stack" onSubmit={handleSubmit} noValidate>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="register-name">
            Full name
          </label>
          <input
            id="register-name"
            className="nrp-input"
            required
            minLength={2}
            maxLength={150}
            autoComplete="name"
            value={fullName}
            onChange={(event) => setFullName(event.target.value)}
          />
          {fields.fullName ? (
            <p className="nrp-field__error">{fields.fullName}</p>
          ) : null}
        </div>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="register-email">
            Email address
          </label>
          <input
            id="register-email"
            className="nrp-input"
            type="email"
            required
            maxLength={255}
            autoComplete="username"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />
          {fields.email ? <p className="nrp-field__error">{fields.email}</p> : null}
        </div>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="register-password">
            Password
          </label>
          <input
            id="register-password"
            className="nrp-input"
            type="password"
            required
            minLength={MIN_PASSWORD_LENGTH}
            maxLength={200}
            autoComplete="new-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            aria-describedby="register-password-hint"
          />
          <p className="nrp-field__hint" id="register-password-hint">
            Use at least {MIN_PASSWORD_LENGTH} characters. Avoid your name, email
            address, or a very repetitive password.
          </p>
          {tooShort ? (
            <p className="nrp-field__error">
              Use at least {MIN_PASSWORD_LENGTH} characters.
            </p>
          ) : null}
          {fields.password ? (
            <p className="nrp-field__error">{fields.password}</p>
          ) : null}
        </div>
        <div className="nrp-field">
          <label className="nrp-field__label" htmlFor="register-confirm">
            Confirm password
          </label>
          <input
            id="register-confirm"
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
          {submitting ? 'Creating your account…' : 'Create account'}
        </button>
      </form>
      <p>
        Already registered? <Link to="/login">Sign in</Link>.
      </p>
    </div>
  );
}
