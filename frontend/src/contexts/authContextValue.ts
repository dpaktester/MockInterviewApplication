import { createContext } from 'react';
import type { AuthUser, RoleCode } from '../types/api';
import type { RegisterPayload } from '../services/authService';

/**
 * Who is signed in, and what they are allowed to see.
 *
 * The roles here drive navigation and route guards only. They are a usability
 * device: hiding a link the user cannot use. Every one of these checks is
 * enforced again on the server, because anything decided in the browser can
 * be edited in the browser.
 *
 * The context object and its type live apart from the provider component so
 * that the provider module exports a component and nothing else, which is
 * what keeps fast refresh working during development.
 */
export interface AuthContextValue {
  user: AuthUser | null;
  /** True until the stored token has been exchanged for a user (or failed). */
  initializing: boolean;
  isAuthenticated: boolean;
  signIn(email: string, password: string): Promise<AuthUser>;
  signUp(payload: RegisterPayload): Promise<AuthUser>;
  signOut(): Promise<void>;
  /** Re-read `/users/me`, e.g. after an administrator changes roles. */
  refreshUser(): Promise<void>;
  hasRole(...roles: RoleCode[]): boolean;
  isAdmin: boolean;
  /**
   * Specification rule: candidates and administrators may author questions,
   * the recruiter/interviewer role may not.
   */
  canAuthorQuestions: boolean;
}

export const AuthContext = createContext<AuthContextValue | undefined>(
  undefined,
);
