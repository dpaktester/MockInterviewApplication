/**
 * Shared API types.
 *
 * These mirror the backend DTOs documented in `docs/api-documentation.md`.
 * They are hand-written rather than generated: a generator would be one more
 * step between cloning the repository and a working build. The cost is that a
 * backend change has to be reflected here, which is why anything safety
 * relevant (roles, statuses) is a union of literals rather than `string` - a
 * stale value then fails to compile instead of failing at runtime.
 */

export type RoleCode =
  | 'ROLE_CANDIDATE'
  | 'ROLE_RECRUITER'
  | 'ROLE_ADMIN'
  | 'ROLE_ORG_MANAGER';

export type UserStatus =
  | 'ACTIVE'
  | 'SUSPENDED'
  | 'PENDING_VERIFICATION'
  | 'LOCKED';

export interface AuthUser {
  id: string;
  email: string;
  fullName: string;
  status: UserStatus;
  emailVerified: boolean;
  roles: RoleCode[];
  organizationId?: string | null;
  organizationName?: string | null;
  lastLoginAt?: string | null;
  createdAt: string;
}

export interface TokenPair {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

/** The single error shape every endpoint uses. */
export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  traceId?: string;
  fieldErrors?: { field: string; message: string }[];
}

export interface Page<T> {
  content: T[];
  number: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD' | 'EXPERT';

export type SessionStatus =
  | 'CREATED'
  | 'IN_PROGRESS'
  | 'SUBMITTED'
  | 'SCORED'
  | 'EXPIRED'
  | 'ABANDONED';

export type SectionType = 'OBJECTIVE' | 'CODING' | 'BEHAVIORAL';

export interface JobFamily {
  id: string;
  code: string;
  name: string;
}

export interface JobRole {
  id: string;
  code: string;
  title: string;
  jobFamilyId?: string;
}

export interface Skill {
  id: string;
  code: string;
  name: string;
}

export interface ExperienceBand {
  id: string;
  code: string;
  label: string;
  minMonths: number;
  maxMonths?: number | null;
}
