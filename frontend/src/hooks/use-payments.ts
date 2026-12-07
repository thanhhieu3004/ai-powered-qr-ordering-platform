'use client';

import { useMutation, useQuery } from '@tanstack/react-query';
import { apiGet, apiPost } from '@/lib/api';
import type { PayRequest, PayResponse, TransactionResponse } from '@/types/domain';

export function usePay() {
  return useMutation({
    mutationFn: ({ body, idempotencyKey }: { body: PayRequest; idempotencyKey: string }) =>
      apiPost<PayResponse>('/api/payment/pay', body, {
        headers: { 'Idempotency-Key': idempotencyKey },
      }),
  });
}

export function useTransaction(id: string | null) {
  return useQuery({
    queryKey: ['transaction', id],
    queryFn: () => apiGet<TransactionResponse>(`/api/payment/transactions/${id}`),
    enabled: !!id,
  });
}
