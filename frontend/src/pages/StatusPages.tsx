import { Link } from 'react-router-dom';

export function ForbiddenPage() {
  return (
    <div className="nrp-page nrp-stack">
      <h1>You do not have access to this page</h1>
      <p>
        Your account does not hold the role this area requires. If you think
        that is wrong, ask an administrator to check your roles.
      </p>
      <p>
        <Link className="nrp-button" to="/dashboard">
          Back to your dashboard
        </Link>
      </p>
    </div>
  );
}

export function NotFoundPage() {
  return (
    <div className="nrp-page nrp-stack">
      <h1>Page not found</h1>
      <p>The page you requested does not exist.</p>
      <p>
        <Link className="nrp-button" to="/">
          Back to the home page
        </Link>
      </p>
    </div>
  );
}
