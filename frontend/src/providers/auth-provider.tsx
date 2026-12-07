'use client';

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { AuthUser } from '@/types/api';
import * as authApi from '@/lib/auth';
import { getStoredUser, getToken, isTokenExpiringSoon } from '@/lib/token';

interface AuthContextValue {
  user: AuthUser | null;
  loading: boolean;
  login: (username: string, password: string) => Promise<AuthUser>;
  logout: () => void;
  hasRole: (...roles: string[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const stored = getStoredUser();
    setUser(stored);

    async function ensureFresh() {
      if (getToken() && isTokenExpiringSoon()) {
        try {
          const refreshed = await authApi.refreshSession();
          if (refreshed) setUser(refreshed);
        } catch {
          /* ignore — sẽ đăng xuất khi request 401 */
        }
      }
      setLoading(false);
    }
    void ensureFresh();
  }, []);

  const login = useCallback(async (username: string, password: string) => {
    const next = await authApi.login(username, password);
    setUser(next);
    return next;
  }, []);

  const logout = useCallback(() => {
    setUser(null);
    authApi.logout();
  }, []);

  const hasRole = useCallback(
    (...roles: string[]) => {
      if (!user) return false;
      return roles.some((r) => user.roles.includes(r));
    },
    [user],
  );

  const value = useMemo<AuthContextValue>(
    () => ({ user, loading, login, logout, hasRole }),
    [user, loading, login, logout, hasRole],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth phải dùng bên trong AuthProvider');
  return ctx;
}
