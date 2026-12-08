'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiGet, apiPost } from '@/lib/api';
import type { AddOrderItemRequest, CreateOrderRequest, Order, OrderStatus } from '@/types/domain';

export function useOrder(id: string | null, refetchInterval?: number) {
  return useQuery({
    queryKey: ['order', id],
    queryFn: () => apiGet<Order>(`/api/orders/${id}`),
    enabled: !!id,
    refetchInterval,
  });
}

export function useTableOrders(tableId: number | null, refetchInterval?: number) {
  return useQuery({
    queryKey: ['orders', 'table', tableId],
    queryFn: () => apiGet<Order[]>(`/api/orders/by-table/${tableId}`),
    enabled: tableId != null,
    refetchInterval,
  });
}

export function useCreateOrder() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateOrderRequest) => apiPost<Order>('/api/orders', body),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['tables'] }),
  });
}

export function useAddOrderItem(orderId: string) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: AddOrderItemRequest) => apiPost<Order>(`/api/orders/${orderId}/items`, body),
    onSuccess: (order) => qc.setQueryData(['order', order.id], order),
  });
}

export type OrderAction = 'confirm' | 'prepare' | 'ready' | 'serve' | 'pay' | 'cancel';

export const ORDER_ACTION_LABEL: Record<OrderAction, string> = {
  confirm: 'Xác nhận',
  prepare: 'Bắt đầu làm',
  ready: 'Sẵn sàng',
  serve: 'Phục vụ',
  pay: 'Thanh toán',
  cancel: 'Huỷ đơn',
};

export function useOrderAction(orderId: string) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (action: OrderAction) => apiPost<Order>(`/api/orders/${orderId}/${action}`),
    onSuccess: (order) => qc.setQueryData(['order', order.id], order),
  });
}

export function nextOrderActions(status: OrderStatus): OrderAction[] {
  switch (status) {
    case 'DRAFT':
      return ['confirm', 'cancel'];
    case 'CONFIRMED':
      return ['prepare', 'cancel'];
    case 'PREPARING':
      return ['ready', 'cancel'];
    case 'READY':
      return ['serve', 'cancel'];
    case 'SERVED':
      return ['pay', 'cancel'];
    default:
      return [];
  }
}
