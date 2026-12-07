'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiGet, apiPost } from '@/lib/api';
import type {
  AvailableTable,
  Booking,
  CreateBookingRequest,
  StatusUpdate,
  TableResponse,
} from '@/types/domain';

export function useTables() {
  return useQuery({
    queryKey: ['tables'],
    queryFn: () => apiGet<TableResponse[]>('/api/tables'),
  });
}

export function useAvailableTables(
  params: { startTime: string; endTime: string; partySize: number } | null,
) {
  return useQuery({
    queryKey: ['tables', 'available', params],
    queryFn: () =>
      apiGet<AvailableTable[]>('/api/tables/available', {
        params: {
          startTime: params!.startTime,
          endTime: params!.endTime,
          partySize: params!.partySize,
        },
      }),
    enabled: !!params,
  });
}

export function useBooking(id: string | null) {
  return useQuery({
    queryKey: ['booking', id],
    queryFn: () => apiGet<Booking>(`/api/bookings/${id}`),
    enabled: !!id,
  });
}

export function useCreateBooking() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ body, idempotencyKey }: { body: CreateBookingRequest; idempotencyKey: string }) =>
      apiPost<Booking>('/api/bookings', body, { headers: { 'Idempotency-Key': idempotencyKey } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['tables'] }),
  });
}

export function useBookingAction() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, action }: { id: string; action: 'checkin' | 'cancel' }) =>
      apiPost<Booking>(`/api/bookings/${id}/${action}`),
    onSuccess: (booking) => qc.invalidateQueries({ queryKey: ['booking', booking.id] }),
  });
}

export type BookingStatusEvent = StatusUpdate;
