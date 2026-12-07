'use client';

import axios from 'axios';
import type { AuthUser } from '@/types/api';
import {
  clearTokens,
  decodeJwt,
  getRefreshToken,
  setStoredUser,
  setTokens,
} from './token';

export const KEYCLOAK_URL = process.env.NEXT_PUBLIC_KEYCLOAK_URL ?? 'http://localhost:8180';
export const KEYCLOAK_REALM = process.env.NEXT_PUBLIC_KEYCLOAK_REALM ?? 'restaurant-realm';
export const KEYCLOAK_CLIENT_ID = process.env.NEXT_PUBLIC_KEYCLOAK_CLIENT_ID ?? 'api-gateway';

const tokenEndpoint = `${KEYCLOAK_URL}/realms/${KEYCLOAK_REALM}/protocol/openid-connect/token`;

interface KeycloakTokenResponse {
  access_token: string;
  refresh_token?: string;
  expires_in: number;
}

function buildUser(accessToken: string, fallbackUsername?: string): AuthUser {
  const claims = decodeJwt(accessToken) ?? {};
  const realmAccess = claims.realm_access as { roles?: string[] } | undefined;
  const preferred = claims.preferred_username as string | undefined;
  return {
    username: preferred ?? fallbackUsername ?? 'user',
    subject: (claims.sub as string) ?? '',
    roles: realmAccess?.roles ?? [],
    displayName: (claims.name as string) ?? preferred ?? fallbackUsername,
  };
}

function persist(token: KeycloakTokenResponse, username?: string): AuthUser {
  setTokens(token.access_token, token.refresh_token ?? null, token.expires_in);
  const user = buildUser(token.access_token, username);
  setStoredUser(user);
  return user;
}

export async function login(username: string, password: string): Promise<AuthUser> {
  const body = new URLSearchParams({
    grant_type: 'password',
    client_id: KEYCLOAK_CLIENT_ID,
    username,
    password,
  });
  const { data } = await axios.post<KeycloakTokenResponse>(tokenEndpoint, body, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
  });
  return persist(data, username);
}

export async function refreshSession(): Promise<AuthUser | null> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) return null;
  const body = new URLSearchParams({
    grant_type: 'refresh_token',
    client_id: KEYCLOAK_CLIENT_ID,
    refresh_token: refreshToken,
  });
  const { data } = await axios.post<KeycloakTokenResponse>(tokenEndpoint, body, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
  });
  return persist(data);
}

export function logout() {
  clearTokens();
  if (typeof window !== 'undefined') {
    window.location.href = '/login';
  }
}
