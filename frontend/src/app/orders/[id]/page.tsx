'use client';

import Link from 'next/link';
import { useParams } from 'next/navigation';
import { useState } from 'react';
import { ArrowLeft, Plus, RefreshCw } from 'lucide-react';
import { toast } from 'sonner';
import { RequireAuth } from '@/components/require-auth';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Select } from '@/components/ui/field';
import { Badge, EmptyState, Spinner } from '@/components/ui/misc';
import { useDishes } from '@/hooks/use-menu';
import { nextOrderActions, useAddOrderItem, useOrder, useOrderAction, ORDER_ACTION_LABEL } from '@/hooks/use-orders';
import { usePay } from '@/hooks/use-payments';
import { idempotencyKey } from '@/lib/api';
import { ORDER_STATUS_COLOR, ORDER_STATUS_LABEL, PAYMENT_STATUS_LABEL } from '@/lib/constants';
import { formatCurrency, formatDateTime } from '@/lib/format';
import type { PaymentMethod } from '@/types/domain';

function OrderDetail() {
  const params = useParams<{ id: string }>();
  const orderId = params.id;
  const order = useOrder(orderId, 8000);
  const dishes = useDishes();
  const addItem = useAddOrderItem(orderId);
  const action = useOrderAction(orderId);
  const pay = usePay();

  const [dishId, setDishId] = useState('');
  const [quantity, setQuantity] = useState(1);
  const [method, setMethod] = useState<PaymentMethod>('VNPAY');
  const [payResult, setPayResult] = useState<{ transactionId: string; status: string; payUrl: string | null } | null>(null);

  if (order.isLoading) {
    return (
      <div className="flex justify-center py-20">
        <Spinner className="h-8 w-8" />
      </div>
    );
  }
  if (order.isError || !order.data) {
    return <EmptyState title="Không tìm thấy đơn" description="Kiểm tra lại Order ID." />;
  }

  const data = order.data;

  function onAddItem(e: React.FormEvent) {
    e.preventDefault();
    if (!dishId) return;
    addItem.mutate(
      { dishId, quantity, note: null },
      {
        onSuccess: () => {
          toast.success('Đã thêm món');
          setDishId('');
          setQuantity(1);
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Thêm món thất bại'),
      },
    );
  }

  function runAction(name: ReturnType<typeof nextOrderActions>[number]) {
    action.mutate(name, {
      onSuccess: () => toast.success(`Đã ${ORDER_ACTION_LABEL[name].toLowerCase()}`),
      onError: (err) => toast.error(err instanceof Error ? err.message : 'Thao tác thất bại'),
    });
  }

  function doPay() {
    pay.mutate(
      {
        body: {
          method,
          amount: data.totalAmount,
          orderId: data.id,
          bookingId: data.bookingId,
          orderInfo: `Thanh toán đơn ${data.id.slice(0, 8)}`,
        },
        idempotencyKey: idempotencyKey(),
      },
      {
        onSuccess: (res) => {
          setPayResult({ transactionId: res.transactionId, status: res.status, payUrl: res.payUrl });
          toast.success('Đã tạo giao dịch thanh toán');
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Tạo thanh toán thất bại'),
      },
    );
  }

  return (
    <div className="mx-auto max-w-4xl">
      <Link href="/orders" className="mb-4 inline-flex items-center gap-1 text-sm text-slate-500 hover:text-brand-600">
        <ArrowLeft className="h-4 w-4" /> Về danh sách đơn
      </Link>

      <Card className="mb-6">
        <CardHeader className="flex-row items-center justify-between">
          <div>
            <CardTitle className="text-lg">Đơn {data.id.slice(0, 8)}…</CardTitle>
            <p className="text-xs text-slate-400">Bàn #{data.tableId} · {formatDateTime(data.createdAt)}</p>
          </div>
          <div className="flex items-center gap-2">
            <Badge className={ORDER_STATUS_COLOR[data.status]}>{ORDER_STATUS_LABEL[data.status]}</Badge>
            <Button variant="ghost" size="sm" onClick={() => order.refetch()}>
              <RefreshCw className="h-4 w-4" />
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          {data.items.length === 0 ? (
            <p className="text-sm text-slate-500">Chưa có món. Thêm món bên dưới.</p>
          ) : (
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-slate-100 text-left text-xs uppercase text-slate-400">
                  <th className="py-2">Món</th>
                  <th className="py-2 text-center">SL</th>
                  <th className="py-2 text-right">Đơn giá</th>
                  <th className="py-2 text-right">Thành tiền</th>
                </tr>
              </thead>
              <tbody>
                {data.items.map((it, i) => (
                  <tr key={`${it.dishId}-${i}`} className="border-b border-slate-50">
                    <td className="py-2 text-slate-700">{it.dishName}</td>
                    <td className="py-2 text-center">{it.quantity}</td>
                    <td className="py-2 text-right text-slate-500">{formatCurrency(it.unitPrice)}</td>
                    <td className="py-2 text-right font-medium">
                      {formatCurrency(it.unitPrice * it.quantity)}
                    </td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr>
                  <td colSpan={3} className="py-3 text-right font-medium text-slate-500">
                    Tổng cộng
                  </td>
                  <td className="py-3 text-right text-lg font-bold text-brand-600">
                    {formatCurrency(data.totalAmount)}
                  </td>
                </tr>
              </tfoot>
            </table>
          )}

          <div className="mt-4 flex flex-wrap gap-2">
            {nextOrderActions(data.status).map((a) => (
              <Button
                key={a}
                variant={a === 'cancel' ? 'outline' : 'primary'}
                size="sm"
                loading={action.isPending}
                onClick={() => runAction(a)}
              >
                {ORDER_ACTION_LABEL[a]}
              </Button>
            ))}
          </div>
        </CardContent>
      </Card>

      {data.status === 'DRAFT' && (
        <Card className="mb-6">
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Plus className="h-4 w-4 text-brand-500" /> Thêm món
            </CardTitle>
          </CardHeader>
          <CardContent>
            <form onSubmit={onAddItem} className="grid gap-3 sm:grid-cols-[2fr_auto_auto] sm:items-end">
              <div>
                <Select value={dishId} onChange={(e) => setDishId(e.target.value)}>
                  <option value="">Chọn món…</option>
                  {(dishes.data ?? [])
                    .filter((d) => d.active)
                    .map((d) => (
                      <option key={d.id} value={d.id}>
                        {d.name} — {formatCurrency(d.price)}
                      </option>
                    ))}
                </Select>
              </div>
              <Input
                type="number"
                min={1}
                max={99}
                value={quantity}
                onChange={(e) => setQuantity(Number(e.target.value))}
                className="sm:w-24"
              />
              <Button type="submit" disabled={!dishId} loading={addItem.isPending}>
                Thêm
              </Button>
            </form>
          </CardContent>
        </Card>
      )}

      {(data.status === 'SERVED' || data.status === 'READY' || payResult) && (
        <Card>
          <CardHeader>
            <CardTitle>Thanh toán</CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            {!payResult ? (
              <>
                <div className="flex items-end gap-3">
                  <div className="w-48">
                    <Select value={method} onChange={(e) => setMethod(e.target.value as PaymentMethod)}>
                      <option value="VNPAY">VNPay</option>
                      <option value="MOMO">MoMo</option>
                    </Select>
                  </div>
                  <Button loading={pay.isPending} onClick={doPay}>
                    Thanh toán {formatCurrency(data.totalAmount)}
                  </Button>
                </div>
                <p className="text-xs text-slate-400">
                  Tạo giao dịch (header Idempotency-Key). Sandbox sẽ trả về payUrl để mở cổng thanh toán.
                </p>
              </>
            ) : (
              <div className="space-y-2 text-sm">
                <p className="text-slate-600">
                  Giao dịch <span className="font-mono">{payResult.transactionId.slice(0, 8)}…</span> —{' '}
                  <span className="font-medium">{PAYMENT_STATUS_LABEL[payResult.status as keyof typeof PAYMENT_STATUS_LABEL] ?? payResult.status}</span>
                </p>
                {payResult.payUrl ? (
                  <a href={payResult.payUrl} target="_blank" rel="noreferrer">
                    <Button variant="secondary" size="sm">
                      Mở trang thanh toán
                    </Button>
                  </a>
                ) : (
                  <p className="text-xs text-slate-400">
                    Không có payUrl (có thể do chưa cấu hình sandbox). Đơn sẽ được đánh dấu thanh toán khi
                    gateway gọi callback.
                  </p>
                )}
                <Button
                  variant="outline"
                  size="sm"
                  loading={action.isPending}
                  onClick={() => runAction('pay')}
                >
                  Đánh dấu đơn đã thanh toán
                </Button>
              </div>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  );
}

export default function OrderDetailPage() {
  return (
    <RequireAuth>
      <OrderDetail />
    </RequireAuth>
  );
}
