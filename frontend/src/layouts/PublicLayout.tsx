import { Link, Outlet } from 'react-router-dom';

/**
 * Shell for the pages a signed-out visitor can reach. It carries the skip
 * link and the `<main>` landmark that the signed-in shell provides, so no
 * route is ever rendered without them.
 */
export default function PublicLayout() {
  return (
    <>
      <a className="nrp-skip-link" href="#main-content">
        Skip to main content
      </a>
      <header className="nrp-public-header">
        <Link to="/" className="nrp-shell__brand">
          Next Round Prep
        </Link>
      </header>
      <main id="main-content">
        <Outlet />
      </main>
    </>
  );
}
