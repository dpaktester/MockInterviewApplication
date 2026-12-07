import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { localTokenStore, type TokenStore } from '../services/apiClient';
import * as authService from '../services/authService';
import type { AuthUser, RoleCode, TokenPair } from '../types/api';
import { AuthContext, type AuthContextValue } from './authContextValue';

export interface AuthProviderProps {
  children: ReactNode;
  /** Overridable so tests do not touch localStorage. */
  tokenStore?: TokenStore;
  /** Seeds the user, letting a test render a signed-in tree synchronously. */
  initialUser?: AuthUser | null;
}

export function AuthProvider({
  children,
  tokenStore = localTokenStore,
  initialUser = null,
}: AuthProviderProps) {
  const [user, setUser] = useState<AuthUser | null>(initialUser);
  const [initializing, setInitializing] = useState(
    initialUser === null && tokenStore.read() !== null,
  );

  const loadUser = useCallback(async () => {
    const profile = await authService.fetchCurrentUser();
    setUser(profile);
    return profile;
  }, []);

  useEffect(() => {
    if (initialUser !== null || tokenStore.read() === null) {
      return;
    }
    let cancelled = false;
    void (async () => {
      try {
        const profile = await authService.fetchCurrentUser();
        if (!cancelled) {
          setUser(profile);
        }
      } catch {
        // The stored token is unusable and refreshing it already failed.
        // Clearing it stops every subsequent page from retrying.
        tokenStore.clear();
        if (!cancelled) {
          setUser(null);
        }
      } finally {
        if (!cancelled) {
          setInitializing(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [initialUser, tokenStore]);

  const adopt = useCallback(
    async (tokens: TokenPair) => {
      tokenStore.write(tokens);
      return loadUser();
    },
    [loadUser, tokenStore],
  );

  const signIn = useCallback<AuthContextValue['signIn']>(
    async (email, password) => adopt(await authService.login({ email, password })),
    [adopt],
  );

  const signUp = useCallback<AuthContextValue['signUp']>(
    async (payload) => adopt(await authService.register(payload)),
    [adopt],
  );

  const signOut = useCallback(async () => {
    const tokens = tokenStore.read();
    try {
      if (tokens?.refreshToken) {
        await authService.logout(tokens.refreshToken);
      }
    } catch {
      // A failed revoke must not strand the user in a signed-in UI. The local
      // tokens are discarded either way; the server-side token simply expires.
    } finally {
      tokenStore.clear();
      setUser(null);
    }
  }, [tokenStore]);

  const refreshUser = useCallback(async () => {
    await loadUser();
  }, [loadUser]);

  const value = useMemo<AuthContextValue>(() => {
    const roles = user?.roles ?? [];
    return {
      user,
      initializing,
      isAuthenticated: user !== null,
      signIn,
      signUp,
      signOut,
      refreshUser,
      hasRole: (...wanted: RoleCode[]) => wanted.some((role) => roles.includes(role)),
      isAdmin: roles.includes('ROLE_ADMIN'),
      canAuthorQuestions:
        roles.includes('ROLE_ADMIN') || roles.includes('ROLE_CANDIDATE'),
    };
  }, [user, initializing, signIn, signUp, signOut, refreshUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
