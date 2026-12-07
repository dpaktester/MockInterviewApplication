import { ApiError } from '../services/apiClient';

/**
 * Turn anything thrown by a query or mutation into a sentence worth showing.
 *
 * Raw exception text is not an error message. This keeps the backend's
 * message when there is one, substitutes something actionable for the
 * statuses where the backend message is deliberately vague (401/403 say as
 * little as possible on purpose), and never renders "[object Object]".
 */
export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.status) {
      case 0:
        return error.message;
      case 401:
        return 'Your session has expired. Sign in again to continue.';
      case 403:
        return 'You do not have permission to do that.';
      case 404:
        return 'That item no longer exists, or you do not have access to it.';
      case 409:
        return error.message;
      case 429:
        return 'Too many requests. Wait a moment and try again.';
      default:
        return error.message;
    }
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return 'Something went wrong. Please try again.';
}

/** The per-field messages from a validation failure, keyed by field name. */
export function fieldErrors(error: unknown): Record<string, string> {
  if (!(error instanceof ApiError)) {
    return {};
  }
  return Object.fromEntries(
    error.fieldErrors.map((entry) => [entry.field, entry.message]),
  );
}
