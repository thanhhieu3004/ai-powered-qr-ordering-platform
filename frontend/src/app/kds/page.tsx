'use client';

import { useEffect, useMemo, useState } from 'react';
import { ChefHat, RefreshCw } from 'lucide-react';
import { toast } from 'sonner';
import { useQueryClient } from '@tanstack/react-query';
import { RequireAuth } from '@/components/require-auth';
import { Card, CardContent } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/field';
import { Badge, EmptyState, PageHeader, Spinner } from '@/components/ui/misc';
import { useKdsOrders, useKdsUpdate } from '@/hooks/use-kds';
import { apiUrl } from '@/lib/api';
import { openSse } from '@/lib/sse';
import { KDS_BOARD_STATUSES, KDS_STATUS_COLOR, KDS_STATUS_LABEL } from '@/lib/constants';
import { formatTime } from '@/lib/format';
import type { KdsOrder, KdsStreamEvent, KitchenOrderStatus } from '@/types/domain';

const NEXT_STATUS: Partial<Record<KitchenOrderStatus, { to: KitchenOrderStatus; label: string }>> = {
  NEW: { to: 'PREPARING', label: 'Bắt đầu làm' },
  PREPARING: { to: 'READY', label: 'Xong món' },
  READY: { to: 'SERVED', label: 'Đã phục vụ' },
};

function KdsContent() {
  const [kitchenId, setKitchenId] = useState('KITCHEN-1');
  const [inputKitchen, setInputKitchen] = useState('KITCHEN-1');
  const orders = useKdsOrders(kitchenId);
  const update = useKdsUpdate(kitchenId);
  const qc = useQueryClient();

  // SSE: chỉ cần invalidate để đồng bộ danh sách.
  useEffect(() => {
    const controller = new AbortController();
    void openSse(apiUrl(`/api/kds/stream?kitchenId=${encodeURIComponent(kitchenId)}`), {
      signal: controller.signal,
      onEvent: (event, data) => {
        if (event === 'kds') {
          try {
            const payload = JSON.parse(data) as KdsStreamEvent;
            if (payload.type === 'ORDER_NEW') {
              toast.info(`Đơn mới: bàn ${payload.tableId ?? '—'}`);
            }
          } catch {
            /* ignore */
          }
          void qc.invalidateQueries({ queryKey: ['kds', kitchenId] });
        }
      },
    });
    return () => controller.abort();
  }, [kitchenId, qc]);

  const grouped = useMemo(() => {
    const map = new Map<KitchenOrderStatus, KdsOrder[]>();
    KDS_BOARD_STATUSES.forEach((s) => map.set(s, []));
    (orders.data ?? []).forEach((o) => {
      if (!map.has(o.status)) map.set(o.status, []);
      map.get(o.status)!.push(o);
    });
    return map;
  }, [orders.data]);

  function move(order: KdsOrder, to: KitchenOrderStatus) {
    update.mutate(
      { id: order.id, status: to },
      {
        onSuccess: () => toast.success(`Đơn bàn ${order.tableId ?? '—'} → ${KDS_STATUS_LABEL[to]}`),
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Cập nhật thất bại'),
      },
    );
  }

  return (
    <div>
      <PageHeader
        title="Kitchen Display (KDS)"
        description="Đơn bếp realtime qua SSE. Cập nhật trạng thái khi món xong."
        actions={
          <div className="flex items-center gap-2">
            <Input
              value={inputKitchen}
              onChange={(e) => setInputKitchen(e.target.value)}
              className="w-40"
              placeholder="KITCHEN-1"
            />
            <Button variant="outline" size="sm" onClick={() => setKitchenId(inputKitchen.trim() || 'KITCHEN-1')}>
              Đổi bếp
            </Button>
            <Button variant="ghost" size="sm" onClick={() => orders.refetch()}>
              <RefreshCw className="h-4 w-4" />
            </Button>
          </div>
        }
      />

      {orders.isLoading ? (
        <div className="flex justify-center py-20">
          <Spinner className="h-8 w-8" />
        </div>
      ) : (orders.data ?? []).length === 0 ? (
        <EmptyState
          title="Chưa có đơn nào cho bếp"
          description="Đơn sẽ xuất hiện khi khách xác nhận order (Kafka order.confirmed)."
          icon={<ChefHat className="h-8 w-8 text-slate-300" />}
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-3">
          {KDS_BOARD_STATUSES.map((status) => (
            <div key={status} className="space-y-3">
              <div className="flex items-center justify-between rounded-lg bg-slate-100 px-3 py-2">
                <span className="font-semibold text-slate-700">{KDS_STATUS_LABEL[status]}</span>
                <span className="rounded-full bg-white px-2 py-0.5 text-xs font-medium text-slate-500">
                  {grouped.get(status)?.length ?? 0}
                </span>
              </div>
              {(grouped.get(status) ?? []).map((order) => {
                const next = NEXT_STATUS[order.status];
                return (
                  <Card key={order.id}>
                    <CardContent className="space-y-3 p-4">
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-slate-800">
                          Bàn {order.tableId ?? '—'}
                        </span>
                        <Badge className={KDS_STATUS_COLOR[order.status]}>
                          {KDS_STATUS_LABEL[order.status]}
                        </Badge>
                      </div>
                      <ul className="space-y-1 text-sm text-slate-600">
                        {order.items.map((it, i) => (
                          <li key={i} className="flex justify-between gap-2">
                            <span>
                              {it.quantity}× {it.dishName}
                            </span>
                            {it.note && <span className="text-xs text-slate-400">{it.note}</span>}
                          </li>
                        ))}
                      </ul>
                      <div className="flex items-center justify-between">
                        <span className="text-xs text-slate-400">{formatTime(order.createdAt)}</span>
                        {next && (
                          <Button
                            size="sm"
                            loading={update.isPending}
                            onClick={() => move(order, next.to)}
                          >
                            {next.label}
                          </Button>
                        )}
                      </div>
                    </CardContent>
                  </Card>
                );
              })}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

export default function KdsPage() {
  return (
    <RequireAuth roles={['ADMIN', 'WAITER']}>
      <KdsContent />
    </RequireAuth>
  );
}
