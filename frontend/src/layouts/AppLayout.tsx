import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import type { RoleCode } from '../types/api';

interface NavItem {
  to: string;
  label: string;
  /** Omitted means "any signed-in user". */
  roles?: RoleCode[];
}

/**
 * The navigation model.
 *
 * Note what is absent: there is no question-authoring entry for the recruiter
 * role. The specification forbids an interviewer from writing the questions
 * they will later grade, so "Author a question" is restricted to candidates
 * and administrators here and rejected again by the server.
 */
const NAV_ITEMS: NavItem[] = [
  { to: '/dashboard', label: 'Dashboard' },
  { to: '/profile', label: 'My profile', roles: ['ROLE_CANDIDATE'] },
  { to: '/resume', label: 'My resume', roles: ['ROLE_CANDIDATE'] },
  { to: '/interviews/new', label: 'Start an interview', roles: ['ROLE_CANDIDATE'] },
  { to: '/interviews', label: 'My interviews', roles: ['ROLE_CANDIDATE'] },
  { to: '/progress', label: 'My progress', roles: ['ROLE_CANDIDATE'] },
  { to: '/practice', label: 'Practice', roles: ['ROLE_CANDIDATE'] },
  {
    to: '/questions',
    label: 'Write a question',
    roles: ['ROLE_CANDIDATE'],
  },
  { to: '/skills', label: 'Skills' },
  { to: '/job-descriptions', label: 'Job descriptions' },
  { to: '/recruiter/queue', label: 'Review queue', roles: ['ROLE_RECRUITER', 'ROLE_ADMIN'] },
  {
    to: '/recruiter/candidates',
    label: 'Candidates',
    roles: ['ROLE_RECRUITER', 'ROLE_ORG_MANAGER'],
  },
  { to: '/admin', label: 'Administration', roles: ['ROLE_ADMIN'] },
  { to: '/admin/questions', label: 'Question bank', roles: ['ROLE_ADMIN'] },
  {
    to: '/admin/questions/review',
    label: 'Question approvals',
    roles: ['ROLE_ADMIN'],
  },
];

function initialsOf(fullName: string): string {
  return fullName
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? '')
    .join('');
}

/** The signed-in application shell: header, role-aware sidebar, content. */
export default function AppLayout() {
  const { user, signOut, hasRole } = useAuth();
  const navigate = useNavigate();
  const [navOpen, setNavOpen] = useState(false);

  const visibleItems = NAV_ITEMS.filter(
    (item) => item.roles === undefined || hasRole(...item.roles),
  );

  const handleSignOut = async () => {
    await signOut();
    navigate('/login', { replace: true });
  };

  return (
    <div className="nrp-shell">
      <a className="nrp-skip-link" href="#main-content">
        Skip to main content
      </a>
      <header className="nrp-shell__header">
        <button
          type="button"
          className="nrp-shell__nav-toggle"
          aria-expanded={navOpen}
          aria-controls="primary-navigation"
          onClick={() => setNavOpen((open) => !open)}
        >
          <span className="nrp-visually-hidden">
            {navOpen ? 'Hide navigation' : 'Show navigation'}
          </span>
          <span aria-hidden="true">☰</span>
        </button>
        <Link to="/dashboard" className="nrp-shell__brand">
          Next Round Prep
        </Link>
        <div className="nrp-shell__account">
          {user ? (
            <>
              <span className="nrp-avatar" aria-hidden="true">
                {initialsOf(user.fullName)}
              </span>
              <span className="nrp-shell__account-name">{user.fullName}</span>
              <button
                type="button"
                className="nrp-button nrp-button--secondary"
                onClick={() => {
                  void handleSignOut();
                }}
              >
                Sign out
              </button>
            </>
          ) : null}
        </div>
      </header>
      <div className="nrp-shell__body">
        <nav
          id="primary-navigation"
          aria-label="Primary"
          className={`nrp-shell__nav${navOpen ? ' nrp-shell__nav--open' : ''}`}
        >
          <ul>
            {visibleItems.map((item) => (
              <li key={item.to}>
                <NavLink
                  to={item.to}
                  end={item.to === '/admin' || item.to === '/interviews'}
                  className={({ isActive }) =>
                    [
                      'nrp-nav-link',
                      item.to === '/admin' ? 'nrp-nav-link--admin' : '',
                      isActive ? 'nrp-nav-link--active' : '',
                    ]
                      .filter(Boolean)
                      .join(' ')
                  }
                  onClick={() => setNavOpen(false)}
                >
                  {item.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
        <main id="main-content" className="nrp-shell__main">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
