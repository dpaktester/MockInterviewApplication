import { Link } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';

/** The public marketing/entry page. */
export default function LandingPage() {
  const { isAuthenticated } = useAuth();

  return (
    <div className="nrp-page nrp-stack">
      <header>
        <h1>Next Round Prep</h1>
        <p>
          Role-aware mock interview preparation: build a profile, generate an
          assessment matched to your target role and experience, and get
          objective, explainable feedback.
        </p>
      </header>
      <section className="nrp-grid" aria-label="Platform capabilities">
        <article className="nrp-card">
          <h2>Adaptive question bank</h2>
          <p>
            Questions are matched to job role, skills, technologies and exact
            years of experience, then balanced across difficulty and topic.
          </p>
        </article>
        <article className="nrp-card">
          <h2>Coding workspace</h2>
          <p>
            Solve challenges in an in-browser editor. Submissions run in an
            isolated execution service, never inside the application process.
          </p>
        </article>
        <article className="nrp-card">
          <h2>Explainable scoring</h2>
          <p>
            Every result carries a calculation breakdown across skills, topics
            and difficulty bands so a score is never a black box.
          </p>
        </article>
      </section>
      <p className="nrp-actions">
        {isAuthenticated ? (
          <Link className="nrp-button" to="/dashboard">
            Go to your dashboard
          </Link>
        ) : (
          <>
            <Link className="nrp-button" to="/login">
              Sign in
            </Link>
            <Link className="nrp-button nrp-button--secondary" to="/register">
              Create an account
            </Link>
          </>
        )}
      </p>
    </div>
  );
}
