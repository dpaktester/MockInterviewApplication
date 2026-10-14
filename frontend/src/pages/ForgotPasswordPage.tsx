import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import Alert from '../components/Alert';
import { forgotPassword } from '../services/authService';
import { errorMessage } from '../utils/errors';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await forgotPassword(email.trim());
      setSent(true);
    } catch (caught) {
      setError(caught);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="nrp-page nrp-page--narrow nrp-stack">
      <h1>Reset your password</h1>
      {error ? <Alert tone="error">{errorMessage(error)}</Alert> : null}
      {sent ? (
        <Alert tone="success" title="Check your inbox">
          {/* Deliberately the same wording whether or not the address exists:
              a different message would let anyone test which emails are
              registered. */}
          If that address has an account, a reset link is on its way. The link
          expires shortly, so use it soon.
        </Alert>
      ) : (
        <form className="nrp-stack" onSubmit={handleSubmit} noValidate>
          <div className="nrp-field">
            <label className="nrp-field__label" htmlFor="forgot-email">
              Email address
            </label>
            <input
              id="forgot-email"
              className="nrp-input"
              type="email"
              required
              autoComplete="username"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          </div>
          <button className="nrp-button" type="submit" disabled={submitting}>
            {submitting ? 'Sending…' : 'Send reset link'}
          </button>
        </form>
      )}
      <p>
        <Link to="/login">Back to sign in</Link>
      </p>
    </div>
  );
}
