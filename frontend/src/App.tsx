import { Link, Route, Routes } from 'react-router-dom';

/**
 * Application shell. Feature routes are registered by later phases; this
 * component owns the skip link, the landing page and the catch-all 404.
 */
function LandingPage() {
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
      <p>
        <Link className="nrp-button" to="/login">
          Sign in
        </Link>
      </p>
    </div>
  );
}

function PlaceholderRoute({ title }: { title: string }) {
  return (
    <div className="nrp-page">
      <h1>{title}</h1>
      <p>
        This area is wired up in a later implementation phase. Return to the{' '}
        <Link to="/">home page</Link>.
      </p>
    </div>
  );
}

function NotFoundPage() {
  return (
    <div className="nrp-page">
      <h1>Page not found</h1>
      <p>
        The page you requested does not exist. Return to the{' '}
        <Link to="/">home page</Link>.
      </p>
    </div>
  );
}

export default function App() {
  return (
    <>
      <a className="nrp-skip-link" href="#main-content">
        Skip to main content
      </a>
      <main id="main-content">
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<PlaceholderRoute title="Sign in" />} />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </main>
    </>
  );
}
