/** Chuẩn envelope trả về từ mọi service (shared ApiResponse). */
export interface ApiEnvelope<T> {
  success: boolean;
  data: T;
  error: ApiErrorBody | null;
  timestamp: string;
}

export interface ApiErrorBody {
  code: string;
  message: string;
}

/** PageResponse<T> (shared). */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface AuthUser {
  username: string;
  subject: string;
  roles: string[];
  displayName?: string;
}

export type Role = 'ADMIN' | 'WAITER' | 'CUSTOMER';
