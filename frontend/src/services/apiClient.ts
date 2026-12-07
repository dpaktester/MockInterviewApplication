import axios, {
  AxiosError,
  AxiosInstance,
  AxiosRequestConfig,
  InternalAxiosRequestConfig,
} from 'axios';
import type { ApiErrorBody, TokenPair } from '../types/api';

/**
 * The single axios instance every service uses.
 *
 * Two behaviours justify a hand-written client rather than bare axios calls:
 *
 * 1. **Refresh with a single flight.** An expired access token typically
 *    surfaces as several simultaneous 401s, because a page loads several
 *    queries at once. Refreshing once per 401 would burn the whole rotated
 *    refresh chain and - since the backend treats a replayed refresh token as
 *    theft - log the user out. So the first 401 starts a refresh and every
 *    other request waits on that same promise.
 *
 * 2. **One error shape.** The backend always returns the documented error
 *    body. Unwrapping it here means components handle `ApiError` and never
 *    reach into `error.response.data`.
 */

const DEFAULT_BASE_URL = '/api/v1';

function normalizeApiBaseUrl(baseUrl: string): string {
  const normalized = baseUrl.replace(/\/+$/, '');
  return normalized.endsWith('/api') ? `${normalized}/v1` : normalized;
}

/** Thrown for every non-2xx response, with the backend's error body attached. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: { field: string; message: string }[];
  readonly traceId?: string;

  constructor(status: number, body?: Partial<ApiErrorBody>, fallback?: string) {
    super(body?.message ?? fallback ?? 'The request failed.');
    this.name = 'ApiError';
    this.status = status;
    this.code = body?.error ?? 'UNKNOWN';
    this.fieldErrors = body?.fieldErrors ?? [];
    this.traceId = body?.traceId;
  }

  /** The message for a given form field, if the backend rejected it. */
  fieldError(field: string): string | undefined {
    return this.fieldErrors.find((candidate) => candidate.field === field)?.message;
  }
}

export interface TokenStore {
  read(): TokenPair | null;
  write(tokens: TokenPair): void;
  clear(): void;
}

/**
 * Tokens live in localStorage.
 *
 * This is a deliberate, documented trade-off. httpOnly cookies would resist
 * XSS better, but they need the API and the app on one origin plus CSRF
 * protection on every mutation, and the deployment guide supports serving
 * them separately. The mitigation is that access tokens are short-lived and
 * refresh tokens rotate on every use, so a stolen pair has a small window and
 * replaying a rotated token revokes the chain. See docs/architecture.md.
 */
const STORAGE_KEY = 'nrp.tokens';

export const localTokenStore: TokenStore = {
  read() {
    try {
      const raw = window.localStorage.getItem(STORAGE_KEY);
      return raw ? (JSON.parse(raw) as TokenPair) : null;
    } catch {
      // A malformed entry is indistinguishable from being logged out, and
      // throwing here would break every page rather than one request.
      return null;
    }
  },
  write(tokens) {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(tokens));
  },
  clear() {
    window.localStorage.removeItem(STORAGE_KEY);
  },
};

interface RetriableConfig extends InternalAxiosRequestConfig {
  /** Set once a request has already been retried after a refresh. */
  _retried?: boolean;
  /** Set on the refresh call itself so a 401 from it is never retried. */
  _isRefresh?: boolean;
}

export interface ApiClientOptions {
  baseUrl?: string;
  tokenStore?: TokenStore;
  /** Called when refreshing fails and the session is over. */
  onSessionExpired?: () => void;
}

export function createApiClient(options: ApiClientOptions = {}): AxiosInstance {
  const tokenStore = options.tokenStore ?? localTokenStore;
  const baseURL = options.baseUrl ?? DEFAULT_BASE_URL;

  const instance = axios.create({
    baseURL,
    // Spring's String[] request parameters bind repeated keys reliably, while
    // Axios' default `key[]` array format does not match those parameter names.
    paramsSerializer: { indexes: null },
  });

  let refreshInFlight: Promise<TokenPair> | null = null;

  const refreshTokens = async (): Promise<TokenPair> => {
    const current = tokenStore.read();
    if (!current?.refreshToken) {
      throw new ApiError(401, undefined, 'No refresh token is stored.');
    }
    // A bare axios call, not `instance`: going through the instance would
    // re-enter the interceptor and recurse on a failing refresh.
    const response = await axios.post<TokenPair>(
      `${baseURL}/auth/refresh`,
      { refreshToken: current.refreshToken },
      { headers: { 'Content-Type': 'application/json' } },
    );
    tokenStore.write(response.data);
    return response.data;
  };

  instance.interceptors.request.use((config: RetriableConfig) => {
    const tokens = tokenStore.read();
    if (tokens?.accessToken && !config._isRefresh) {
      config.headers.set('Authorization', `Bearer ${tokens.accessToken}`);
    }
    return config;
  });

  instance.interceptors.response.use(
    (response) => response,
    async (error: AxiosError<ApiErrorBody>) => {
      const config = error.config as RetriableConfig | undefined;
      const status = error.response?.status;

      const canRetry =
        status === 401 &&
        config !== undefined &&
        !config._retried &&
        !config._isRefresh &&
        tokenStore.read()?.refreshToken !== undefined;

      if (canRetry) {
        config._retried = true;
        try {
          // Every concurrent 401 waits on the same refresh. Rotating the
          // refresh token more than once would revoke the chain.
          refreshInFlight = refreshInFlight ?? refreshTokens();
          const tokens = await refreshInFlight;
          config.headers.set('Authorization', `Bearer ${tokens.accessToken}`);
          return await instance.request(config);
        } catch {
          tokenStore.clear();
          options.onSessionExpired?.();
          throw new ApiError(401, error.response?.data, 'Your session has expired.');
        } finally {
          refreshInFlight = null;
        }
      }

      if (error.response) {
        throw new ApiError(error.response.status, error.response.data);
      }
      // No response at all: the network failed or the API is down. That is a
      // different problem from a rejected request and should read like one.
      throw new ApiError(
        0,
        undefined,
        'Could not reach the server. Check your connection and try again.',
      );
    },
  );

  return instance;
}

/** The instance the application uses. Tests build their own. */
export const apiClient = createApiClient({
  baseUrl: normalizeApiBaseUrl(
    import.meta.env.VITE_API_BASE_URL ?? DEFAULT_BASE_URL,
  ),
  onSessionExpired: () => {
    // A full navigation rather than a router push: the session is gone, and
    // discarding all in-memory state is the safest response.
    if (!window.location.pathname.startsWith('/login')) {
      window.location.assign('/login?expired=1');
    }
  },
});

export async function get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return (await apiClient.get<T>(url, config)).data;
}

export async function post<T>(
  url: string,
  body?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  return (await apiClient.post<T>(url, body, config)).data;
}

export async function put<T>(
  url: string,
  body?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  return (await apiClient.put<T>(url, body, config)).data;
}

export async function patch<T>(
  url: string,
  body?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  return (await apiClient.patch<T>(url, body, config)).data;
}

export async function del<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return (await apiClient.delete<T>(url, config)).data;
}
