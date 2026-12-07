import axios, { AxiosError, type AxiosRequestConfig } from 'axios';
import type { ApiEnvelope } from '@/types/api';
import { getToken, isTokenExpiringSoon } from './token';

export const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? 'http://localhost:8087';

export class ApiError extends Error {
  code: string;
  status?: number;

  constructor(message: string, code = 'ERROR', status?: number) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
    this.status = status;
  }
}

export const http = axios.create({
  baseURL: API_BASE_URL,
  headers: { 'Content-Type': 'application/json' },
});

http.interceptors.request.use(async (config) => {
  // Refresh token sớm nếu sắp hết hạn (chỉ khi token đã tồn tại).
  if (getToken() && isTokenExpiringSoon()) {
    try {
      const { refreshSession } = await import('./auth');
      await refreshSession();
    } catch {
      /* refresh thất bại — để request chạy tiếp và xử lý 401 bên dưới */
    }
  }
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiEnvelope<unknown>>) => {
    const status = error.response?.status;
    const body = error.response?.data;
    const code = body?.error?.code ?? (status === 429 ? 'RATE_LIMITED' : 'ERROR');
    const message =
      body?.error?.message ??
      (status === 429
        ? 'Bạn thao tác quá nhanh, vui lòng thử lại sau.'
        : error.message);
    // 401 -> token hết hạn/không hợp lệ
    if (status === 401 && typeof window !== 'undefined') {
      window.localStorage.removeItem('booking.access_token');
      window.localStorage.removeItem('booking.refresh_token');
      window.localStorage.removeItem('booking.expires_at');
      window.localStorage.removeItem('booking.user');
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login';
      }
    }
    return Promise.reject(new ApiError(message, code, status));
  },
);

function unwrap<T>(envelope: ApiEnvelope<T>): T {
  if (!envelope.success) {
    throw new ApiError(envelope.error?.message ?? 'Request thất bại', envelope.error?.code ?? 'ERROR');
  }
  return envelope.data;
}

export async function apiGet<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.get<ApiEnvelope<T>>(url, config);
  return unwrap(res.data);
}

export async function apiPost<T>(url: string, body?: unknown, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.post<ApiEnvelope<T>>(url, body, config);
  return unwrap(res.data);
}

export async function apiPut<T>(url: string, body?: unknown, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.put<ApiEnvelope<T>>(url, body, config);
  return unwrap(res.data);
}

export async function apiPatch<T>(url: string, body?: unknown, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.patch<ApiEnvelope<T>>(url, body, config);
  return unwrap(res.data);
}

export async function apiDelete<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  const res = await http.delete<ApiEnvelope<T>>(url, config);
  return unwrap(res.data);
}

/** URL tuyệt đối tới gateway (dùng cho SSE qua fetch). */
export function apiUrl(path: string): string {
  return `${API_BASE_URL}${path.startsWith('/') ? '' : '/'}${path}`;
}

/** Tạo ID duy nhất cho header Idempotency-Key. */
export function idempotencyKey(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID();
  }
  return `idem-${Date.now()}-${Math.random().toString(16).slice(2)}`;
}
