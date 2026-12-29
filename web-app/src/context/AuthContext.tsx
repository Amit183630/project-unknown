import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { authApi } from '../api/authApi';
import {
  clearTokens,
  getCachedUser,
  getStoredRefreshToken,
  hasValidAccessToken,
  refreshSessionSingleFlight,
  setCachedUser,
  setSessionExpiredHandler,
  setTokens,
} from '../api/client';
import { userApi } from '../api/userApi';
import type { AuthTokensResponse, UserResponse } from '../types/api';

interface AuthContextValue {
  user: UserResponse | null;
  isAuthenticated: boolean;
  isAdmin: boolean;
  isLoading: boolean;
  applySession: (tokens: AuthTokensResponse) => void;
  setUser: (user: UserResponse | null) => void;
  refreshUser: () => Promise<UserResponse | null>;
  logout: () => Promise<void>;
  clearLocalSession: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUserState] = useState<UserResponse | null>(() =>
    hasValidAccessToken() ? getCachedUser<UserResponse>() : null,
  );
  const [isLoading, setIsLoading] = useState(true);
  const bootstrappedRef = useRef(false);

  const setUser = useCallback((next: UserResponse | null) => {
    setCachedUser(next);
    setUserState(next);
  }, []);

  const clearLocalSession = useCallback(() => {
    clearTokens();
    setUserState(null);
  }, []);

  const applySession = useCallback((tokens: AuthTokensResponse) => {
    setTokens(tokens);
    setUserState(tokens.user);
  }, []);

  const refreshUser = useCallback(async () => {
    try {
      const me = await userApi.getMe();
      setUser(me);
      return me;
    } catch {
      return null;
    }
  }, []);

  const logout = useCallback(async () => {
    const refreshToken = getStoredRefreshToken();
    try {
      if (refreshToken) {
        await authApi.logout(refreshToken);
      }
    } catch {
      // Clear local session even if backend revocation fails
    } finally {
      clearLocalSession();
    }
  }, [clearLocalSession]);

  useEffect(() => {
    setSessionExpiredHandler(() => {
      setUser(null);
    });

    if (bootstrappedRef.current) {
      return;
    }
    bootstrappedRef.current = true;

    (async () => {
      // Reuse still-valid tab access token on reload — avoids unnecessary /auth/refresh rotation
      if (hasValidAccessToken()) {
        try {
          const me = await userApi.getMe();
          setUser(me);
          setIsLoading(false);
          return;
        } catch {
          // Fall through to refresh if /me failed
        }
      }

      if (!getStoredRefreshToken()) {
        setIsLoading(false);
        return;
      }

      const tokens = await refreshSessionSingleFlight();
      setUser(tokens?.user ?? null);
      setIsLoading(false);
    })();
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: Boolean(user),
      isAdmin: Boolean(user?.roles.includes('ADMIN')),
      isLoading,
      applySession,
      setUser,
      refreshUser,
      logout,
      clearLocalSession,
    }),
    [user, isLoading, applySession, setUser, refreshUser, logout, clearLocalSession],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
