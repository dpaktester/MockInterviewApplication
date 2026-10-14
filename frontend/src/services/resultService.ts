import { apiClient, get, post } from './apiClient';
import type { ProgressPoint, Result } from '../types/api';

/** Scored results, exports, and the progress history chart. */

export function getResult(sessionId: string): Promise<Result> {
  return get<Result>(`/sessions/${sessionId}/result`);
}

/** Recomputes after a reviewer scores the free-text answers. */
export function recomputeResult(sessionId: string): Promise<Result> {
  return post<Result>(`/sessions/${sessionId}/result/recompute`);
}

export function getProgressHistory(candidateId: string): Promise<ProgressPoint[]> {
  return get<ProgressPoint[]>(`/candidates/${candidateId}/progress-history`);
}

export type ExportFormat = 'csv' | 'pdf';

/**
 * Downloads an export.
 *
 * The request goes through the API client rather than a plain anchor so the
 * bearer token is attached and a 401 still triggers the shared refresh; an
 * `<a download>` would send no Authorization header at all.
 */
export async function downloadResultExport(
  sessionId: string,
  format: ExportFormat,
): Promise<Blob> {
  const response = await apiClient.get<Blob>(
    `/sessions/${sessionId}/result/export.${format}`,
    { responseType: 'blob' },
  );
  return response.data;
}
