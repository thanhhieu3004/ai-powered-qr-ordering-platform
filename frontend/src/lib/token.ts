'use client';

import type { AuthUser } from '@/types/api';

const TOKEN_KEY = 'booking.access_token';
const REFRESH_KEY = 'booking.refresh_token';
const EXPIRES_KEY = 'booking.expires_at';
const USER_KEY = 'booking.user';

function isBrowser() {
  return typeof window !== 'undefined';
}

export function getToken(): string | null {
  if (!isBrowser()) return null;
  return window.localStorage.getItem(TOKEN_KEY);
}

export function getRefreshToken(): string | null {
  if (!isBrowser()) return null;
  return window.localStorage.getItem(REFRESH_KEY);
}

export function getExpiresAt(): number {
  if (!isBrowser()) return 0;
  return Number(window.localStorage.getItem(EXPIRES_KEY) ?? 0);
}

export function isTokenExpiringSoon(skewMs = 30_000): boolean {
  const expiresAt = getExpiresAt();
  if (!expiresAt) return true;
  return Date.now() + skewMs >= expiresAt;
}

export function setTokens(accessToken: string, refreshToken: string | null, expiresInSeconds: number) {
  if (!isBrowser()) return;
  window.localStorage.setItem(TOKEN_KEY, accessToken);
  if (refreshToken) window.localStorage.setItem(REFRESH_KEY, refreshToken);
  window.localStorage.setItem(EXPIRES_KEY, String(Date.now() + expiresInSeconds * 1000));
}

export function getStoredUser(): AuthUser | null {
  if (!isBrowser()) return null;
  const raw = window.localStorage.getItem(USER_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthUser;
  } catch {
    return null;
  }
}

export function setStoredUser(user: AuthUser) {
  if (!isBrowser()) return;
  window.localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearTokens() {
  if (!isBrowser()) return;
  window.localStorage.removeItem(TOKEN_KEY);
  window.localStorage.removeItem(REFRESH_KEY);
  window.localStorage.removeItem(EXPIRES_KEY);
  window.localStorage.removeItem(USER_KEY);
}

/** Giải mã payload JWT (không verify chữ ký — chỉ để hiển thị). */
export function decodeJwt(token: string): Record<string, unknown> | null {
  try {
    const payload = token.split('.')[1];
    const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(normalized)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join(''),
    );
    return JSON.parse(json) as Record<string, unknown>;
  } catch {
    return null;
  }
}

export function rolesFromToken(token: string): string[] {
  const claims = decodeJwt(token);
  const realmAccess = claims?.realm_access as { roles?: string[] } | undefined;
  return realmAccess?.roles ?? [];
}
