'use client';

import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useEffect, useMemo, useState } from 'react';
import { ClipboardList, Plus } from 'lucide-react';
import { toast } from 'sonner';
import { RequireAuth } from '@/components/require-auth';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label } from '@/components/ui/field';
import { Badge, PageHeader, Spinner } from '@/components/ui/misc';
import { useTables } from '@/hooks/use-tables';
import { useCreateOrder } from '@/hooks/use-orders';
import { ORDERABLE_TABLE_STATUS, TABLE_STATUS_COLOR, TABLE_STATUS_LABEL } from '@/lib/constants';
import { getTracked, track, type TrackedRef } from '@/lib/tracked';

function OrdersContent() {
  const router = useRouter();
  const tables = useTables();
  const createOrder = useCreateOrder();
  const [selectedTable, setSelectedTable] = useState<number | null>(null);
  const [lookup, setLookup] = useState('');
  const [tracked, setTracked] = useState<TrackedRef[]>([]);

  useEffect(() => {
    setTracked(getTracked('order'));
  }, []);

  const orderableTables = useMemo(
    () => (tables.data ?? []).filter((t) => ORDERABLE_TABLE_STATUS.includes(t.status)),
    [tables.data],
  );

  function startOrder() {
    if (!selectedTable) return;
    createOrder.mutate(
      { tableId: selectedTable },
      {
        onSuccess: (order) => {
          track({ id: order.id, kind: 'order', label: `Bàn ${order.tableId}`, createdAt: new Date().toISOString() });
          toast.success('Đã tạo đơn');
          router.push(`/orders/${order.id}`);
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Tạo đơn thất bại'),
      },
    );
  }

  return (
    <div>
      <PageHeader
        title="Đơn hàng"
        description="Tạo đơn gọi món cho bàn đang phục vụ và theo dõi trạng thái."
      />

      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Plus className="h-4 w-4 text-brand-500" /> Tạo đơn mới
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            {tables.isLoading ? (
              <Spinner />
            ) : orderableTables.length === 0 ? (
              <p className="text-sm text-slate-500">
                Không có bàn nào sẵn sàng gọi món. Khách quét QR trên bàn để mở đơn mới.
              </p>
            ) : (
              <>
                <Label>Chọn bàn</Label>
                <div className="grid gap-2 sm:grid-cols-3">
                  {orderableTables.map((t) => (
                    <button
                      key={t.id}
                      onClick={() => setSelectedTable(t.id)}
                      className={`rounded-lg border p-3 text-left transition ${
                        selectedTable === t.id
                          ? 'border-brand-500 bg-brand-50'
                          : 'border-slate-200 hover:border-brand-300'
                      }`}
                    >
                      <p className="font-semibold text-slate-800">Bàn {t.number}</p>
                      <Badge className={TABLE_STATUS_COLOR[t.status]}>{TABLE_STATUS_LABEL[t.status]}</Badge>
                    </button>
                  ))}
                </div>
                <Button className="w-full" disabled={!selectedTable} loading={createOrder.isPending} onClick={startOrder}>
                  Tạo đơn cho bàn đã chọn
                </Button>
              </>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <ClipboardList className="h-4 w-4 text-brand-500" /> Tra cứu đơn
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="flex gap-2">
              <Input
                placeholder="Nhập Order ID (UUID)"
                value={lookup}
                onChange={(e) => setLookup(e.target.value)}
              />
              <Link href={lookup.trim() ? `/orders/${lookup.trim()}` : '#'}>
                <Button disabled={!lookup.trim()}>Xem</Button>
              </Link>
            </div>

            <div className="border-t border-slate-100 pt-3">
              <p className="mb-2 text-xs font-medium uppercase tracking-wide text-slate-400">
                Đơn gần đây (lưu cục bộ)
              </p>
              {tracked.length === 0 ? (
                <p className="text-sm text-slate-500">Chưa có đơn nào.</p>
              ) : (
                <ul className="space-y-2">
                  {tracked.map((o) => (
                    <li key={o.id}>
                      <Link
                        href={`/orders/${o.id}`}
                        className="flex items-center justify-between rounded-lg border border-slate-200 px-3 py-2 text-sm hover:border-brand-300"
                      >
                        <span className="text-slate-700">{o.label ?? 'Đơn'}</span>
                        <span className="font-mono text-xs text-slate-400">{o.id.slice(0, 8)}…</span>
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}

export default function OrdersPage() {
  return (
    <RequireAuth roles={['ADMIN', 'WAITER']}>
      <OrdersContent />
    </RequireAuth>
  );
}
