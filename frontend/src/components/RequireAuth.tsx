import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';
import type { RoleCode } from '../types/api';

export interface RequireAuthProps {
  /** When given, the user must hold at least one of these roles. */
  roles?: RoleCode[];
}

/**
 * Route guard. Unauthenticated users are sent to the sign-in page with the
 * attempted path remembered; authenticated users without a required role get
 * a 403 page rather than a redirect, so a mis-set role looks like a
 * permissions problem instead of a broken link.
 */
export default function RequireAuth({ roles }: RequireAuthProps) {
  const { isAuthenticated, initializing, hasRole } = useAuth();
  const location = useLocation();

  if (initializing) {
    return (
      <div className="nrp-page" role="status" aria-live="polite">
        <p>Checking your session…</p>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  if (roles && roles.length > 0 && !hasRole(...roles)) {
    return <Navigate to="/forbidden" replace />;
  }

  return <Outlet />;
}
