import axios from 'axios';
import MockAdapter from 'axios-mock-adapter';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError, createApiClient } from '../services/apiClient';
import { memoryTokenStore } from './testUtils';
import type { TokenPair } from '../types/api';

const BASE = 'http://api.test/api/v1';

function tokens(suffix: string): TokenPair {
  return {
    accessToken: `access-${suffix}`,
    refreshToken: `refresh-${suffix}`,
    tokenType: 'Bearer',
    expiresInSeconds: 900,
  };
}

describe('api client', () => {
  let mock: MockAdapter;

  beforeEach(() => {
    // The refresh call bypasses the instance deliberately, so the adapter has
    // to sit on the default axios instance to intercept both.
    mock = new MockAdapter(axios);
  });

  afterEach(() => {
    mock.restore();
  });

  it('attaches the stored access token', async () => {
    const store = memoryTokenStore(tokens('1'));
    const client = createApiClient({ baseUrl: BASE, tokenStore: store });
    mock.onGet(`${BASE}/users/me`).reply((config) => {
      expect(config.headers?.Authorization).toBe('Bearer access-1');
      return [200, { id: 'u1' }];
    });

    const response = await client.get('/users/me');
    expect(response.data).toEqual({ id: 'u1' });
  });

  it('unwraps the backend error body into an ApiError', async () => {
    const client = createApiClient({
      baseUrl: BASE,
      tokenStore: memoryTokenStore(),
    });
    mock.onPost(`${BASE}/questions`).reply(400, {
      timestamp: '2026-01-01T00:00:00Z',
      status: 400,
      error: 'VALIDATION_FAILED',
      message: 'Request validation failed',
      path: '/api/v1/questions',
      fieldErrors: [{ field: 'difficulty', message: 'must be one of EASY, MEDIUM' }],
    });

    const caught = await client.post('/questions', {}).catch((error: unknown) => error);
    expect(caught).toBeInstanceOf(ApiError);
    const apiError = caught as ApiError;
    expect(apiError.status).toBe(400);
    expect(apiError.code).toBe('VALIDATION_FAILED');
    expect(apiError.fieldError('difficulty')).toMatch(/EASY/);
  });

  it('refreshes once for several concurrent 401s and replays them', async () => {
    const store = memoryTokenStore(tokens('old'));
    const client = createApiClient({ baseUrl: BASE, tokenStore: store });

    let refreshCalls = 0;
    mock.onPost(`${BASE}/auth/refresh`).reply(() => {
      refreshCalls += 1;
      return [200, tokens('new')];
    });

    let firstAttempt = true;
    mock.onGet(`${BASE}/assessments`).reply((config) => {
      if (config.headers?.Authorization === 'Bearer access-new') {
        return [200, { content: [] }];
      }
      firstAttempt = false;
      return [401, { status: 401, error: 'UNAUTHENTICATED', message: 'expired' }];
    });

    const results = await Promise.all([
      client.get('/assessments'),
      client.get('/assessments'),
      client.get('/assessments'),
    ]);

    expect(firstAttempt).toBe(false);
    expect(refreshCalls).toBe(1);
    expect(results.every((response) => response.status === 200)).toBe(true);
    expect(store.read()?.accessToken).toBe('access-new');
  });

  it('clears the session when the refresh itself is rejected', async () => {
    const store = memoryTokenStore(tokens('stale'));
    const onSessionExpired = vi.fn();
    const client = createApiClient({
      baseUrl: BASE,
      tokenStore: store,
      onSessionExpired,
    });

    mock.onPost(`${BASE}/auth/refresh`).reply(401, {
      status: 401,
      error: 'UNAUTHENTICATED',
      message: 'refresh token revoked',
    });
    mock.onGet(`${BASE}/users/me`).reply(401, {
      status: 401,
      error: 'UNAUTHENTICATED',
      message: 'expired',
    });

    await expect(client.get('/users/me')).rejects.toBeInstanceOf(ApiError);
    expect(store.read()).toBeNull();
    expect(onSessionExpired).toHaveBeenCalledOnce();
  });

  it('reports an unreachable server distinctly from a rejected request', async () => {
    const client = createApiClient({
      baseUrl: BASE,
      tokenStore: memoryTokenStore(),
    });
    mock.onGet(`${BASE}/catalog/job-roles`).networkError();

    const caught = (await client
      .get('/catalog/job-roles')
      .catch((error: unknown) => error)) as ApiError;
    expect(caught.status).toBe(0);
    expect(caught.message).toMatch(/Could not reach the server/);
  });
});
