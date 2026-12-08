'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiDelete, apiGet, apiPost, apiPut } from '@/lib/api';
import type {
  AdminTableResponse,
  CreateTableRequest,
  TableResponse,
  UpdateTableRequest,
} from '@/types/domain';

// ---------- Public ----------

export function useTables() {
  return useQuery({
    queryKey: ['tables'],
    queryFn: () => apiGet<TableResponse[]>('/api/tables'),
  });
}

export function useTableByQr(qrCode: string | null) {
  return useQuery({
    queryKey: ['table', 'qr', qrCode],
    queryFn: () => apiGet<TableResponse>(`/api/tables/by-qr/${qrCode}`),
    enabled: !!qrCode,
  });
}

// ---------- Admin ----------

export function useAdminTables(includeDeleted = false) {
  return useQuery({
    queryKey: ['admin', 'tables', { includeDeleted }],
    queryFn: () =>
      apiGet<AdminTableResponse[]>('/api/admin/tables', { params: { includeDeleted } }),
  });
}

function invalidateTables(qc: ReturnType<typeof useQueryClient>) {
  qc.invalidateQueries({ queryKey: ['admin', 'tables'] });
  qc.invalidateQueries({ queryKey: ['tables'] });
}

export function useCreateTable() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateTableRequest) => apiPost<AdminTableResponse>('/api/admin/tables', body),
    onSuccess: () => invalidateTables(qc),
  });
}

export function useUpdateTable(id: number) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: UpdateTableRequest) => apiPut<AdminTableResponse>(`/api/admin/tables/${id}`, body),
    onSuccess: () => invalidateTables(qc),
  });
}

export function useDeleteTable() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => apiDelete<null>(`/api/admin/tables/${id}`),
    onSuccess: () => invalidateTables(qc),
  });
}

export function useRegenerateQr() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => apiPost<AdminTableResponse>(`/api/admin/tables/${id}/qr/regenerate`),
    onSuccess: () => invalidateTables(qc),
  });
}

export function useRegenerateQrImage() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => apiPost<AdminTableResponse>(`/api/admin/tables/${id}/qr/regenerate-image`),
    onSuccess: () => invalidateTables(qc),
  });
}