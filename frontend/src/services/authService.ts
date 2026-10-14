import { get, post } from './apiClient';
import type { AuthUser, TokenPair } from '../types/api';

/** Thin wrappers over `/api/v1/auth` and `/api/v1/users/me`. */

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterPayload {
  email: string;
  fullName: string;
  /** The backend enforces a 12 character minimum; the forms mirror that. */
  password: string;
}

export const MIN_PASSWORD_LENGTH = 12;

export function login(payload: LoginPayload): Promise<TokenPair> {
  return post<TokenPair>('/auth/login', payload);
}

export function register(payload: RegisterPayload): Promise<TokenPair> {
  return post<TokenPair>('/auth/register', payload);
}

export function logout(refreshToken: string): Promise<void> {
  return post<void>('/auth/logout', { refreshToken });
}

export function forgotPassword(email: string): Promise<void> {
  return post<void>('/auth/password/forgot', { email });
}

export function resetPassword(token: string, newPassword: string): Promise<void> {
  return post<void>('/auth/password/reset', { token, newPassword });
}

export function changePassword(
  currentPassword: string,
  newPassword: string,
): Promise<void> {
  return post<void>('/auth/password/change', { currentPassword, newPassword });
}

export function fetchCurrentUser(): Promise<AuthUser> {
  return get<AuthUser>('/users/me');
}
