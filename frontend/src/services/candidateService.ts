import { get, put } from './apiClient';
import type {
  CandidateProfile,
  CandidateProfileInput,
  CandidateProgress,
} from '../types/api';

/** The signed-in candidate's own profile. There is no "by id" read here. */

export function getMyProfile(): Promise<CandidateProfile> {
  return get<CandidateProfile>('/candidates/me');
}

/**
 * A full replace, not a patch: the endpoint is `PUT` and the skills list it
 * receives becomes the complete set. A page that sends a partial list will
 * delete the rest, so every caller must send everything it wants kept.
 */
export function replaceMyProfile(
  input: CandidateProfileInput,
): Promise<CandidateProfile> {
  return put<CandidateProfile>('/candidates/me', input);
}

export function getMyProgress(): Promise<CandidateProgress> {
  return get<CandidateProgress>('/candidates/me/progress');
}
