'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiGet, apiPost } from '@/lib/api';
import type { KdsOrder, KitchenOrderStatus } from '@/types/domain';

export function useKdsOrders(kitchenId: string) {
  return useQuery({
    queryKey: ['kds', kitchenId],
    queryFn: () => apiGet<KdsOrder[]>('/api/kds/orders', { params: { kitchenId } }),
    refetchInterval: 15_000,
  });
}

export function useKdsUpdate(kitchenId: string) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: KitchenOrderStatus }) =>
      apiPost<KdsOrder>(`/api/kds/orders/${id}/status`, undefined, { params: { status } }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['kds', kitchenId] }),
  });
}
