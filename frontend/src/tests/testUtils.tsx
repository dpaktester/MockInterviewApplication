import type { ReactElement, ReactNode } from 'react';
import { render, type RenderResult } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from '../contexts/AuthContext';
import type { TokenStore } from '../services/apiClient';
import type { AuthUser, RoleCode, TokenPair } from '../types/api';

/** An in-memory token store so tests never touch `localStorage`. */
export function memoryTokenStore(initial: TokenPair | null = null): TokenStore {
  let tokens = initial;
  return {
    read: () => tokens,
    write: (next) => {
      tokens = next;
    },
    clear: () => {
      tokens = null;
    },
  };
}

export function fakeUser(overrides: Partial<AuthUser> = {}): AuthUser {
  return {
    id: '00000000-0000-0000-0000-000000000001',
    email: 'candidate@nextroundprep.dev',
    fullName: 'Casey Candidate',
    status: 'ACTIVE',
    emailVerified: true,
    roles: ['ROLE_CANDIDATE'],
    organizationId: null,
    organizationName: null,
    lastLoginAt: null,
    createdAt: '2026-01-01T00:00:00Z',
    ...overrides,
  };
}

export function withRoles(...roles: RoleCode[]): AuthUser {
  return fakeUser({ roles });
}

/** A query client that fails fast: retries make a failing test hang. */
export function testQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: false, gcTime: 0, staleTime: 0 },
      mutations: { retry: false },
    },
  });
}

export interface RenderOptions {
  route?: string;
  user?: AuthUser | null;
  tokenStore?: TokenStore;
  queryClient?: QueryClient;
}

/** Render a tree with the router, query client and auth context in place. */
export function renderWithProviders(
  ui: ReactElement,
  { route = '/', user = null, tokenStore, queryClient }: RenderOptions = {},
): RenderResult {
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={queryClient ?? testQueryClient()}>
      <MemoryRouter initialEntries={[route]}>
        <AuthProvider
          tokenStore={tokenStore ?? memoryTokenStore()}
          initialUser={user}
        >
          {children}
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>
  );
  return render(ui, { wrapper });
}
