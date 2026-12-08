'use client';

import { useMemo, useState } from 'react';
import { useParams } from 'next/navigation';
import { useQueryClient } from '@tanstack/react-query';
import { Minus, Plus, ShoppingCart, UtensilsCrossed } from 'lucide-react';
import { toast } from 'sonner';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge, EmptyState, Spinner } from '@/components/ui/misc';
import { DishCard } from '@/components/dish-card';
import { CustomerAiChat } from '@/components/customer-ai-chat';
import { useCategories, useDishes } from '@/hooks/use-menu';
import { useTableByQr } from '@/hooks/use-tables';
import { useTableOrders } from '@/hooks/use-orders';
import { apiPost } from '@/lib/api';
import { ORDER_STATUS_COLOR, ORDER_STATUS_LABEL, TABLE_STATUS_LABEL } from '@/lib/constants';
import { formatCurrency } from '@/lib/format';
import type { Dish, Order } from '@/types/domain';

interface CartLine {
  dish: Dish;
  quantity: number;
}

export default function QrOrderPage() {
  const params = useParams<{ qrCode: string }>();
  const qrCode = params.qrCode;
  const qc = useQueryClient();

  const table = useTableByQr(qrCode);
  const dishes = useDishes();
  const categories = useCategories();
  const tableOrders = useTableOrders(table.data?.id ?? null, 8000);

  const [categoryId, setCategoryId] = useState<number | 'all'>('all');
  const [cart, setCart] = useState<Record<string, CartLine>>({});
  const [submitting, setSubmitting] = useState(false);

  const filtered = useMemo(() => {
    const list = (dishes.data ?? []).filter((d) => d.active);
    if (categoryId === 'all') return list;
    return list.filter((d) => d.categoryId === categoryId);
  }, [dishes.data, categoryId]);

  const lines = useMemo(() => Object.values(cart), [cart]);
  const total = useMemo(
    () => lines.reduce((sum, l) => sum + l.dish.price * l.quantity, 0),
    [lines],
  );
  const itemCount = useMemo(() => lines.reduce((sum, l) => sum + l.quantity, 0), [lines]);

  function addToCart(dish: Dish) {
    setCart((prev) => {
      const existing = prev[dish.id];
      return { ...prev, [dish.id]: { dish, quantity: (existing?.quantity ?? 0) + 1 } };
    });
  }

  function changeQty(dishId: string, delta: number) {
    setCart((prev) => {
      const existing = prev[dishId];
      if (!existing) return prev;
      const next = existing.quantity + delta;
      if (next <= 0) {
        const rest = { ...prev };
        delete rest[dishId];
        return rest;
      }
      return { ...prev, [dishId]: { ...existing, quantity: next } };
    });
  }

  async function submitOrder() {
    if (!table.data || lines.length === 0) return;
    setSubmitting(true);
    try {
      const order = await apiPost<Order>('/api/orders', { tableId: table.data.id });
      for (const line of lines) {
        await apiPost<Order>(`/api/orders/${order.id}/items`, {
          dishId: line.dish.id,
          quantity: line.quantity,
          note: null,
        });
      }
      await apiPost<Order>(`/api/orders/${order.id}/confirm`);
      setCart({});
      await qc.invalidateQueries({ queryKey: ['orders', 'table', table.data.id] });
      toast.success('Đã gửi đơn tới bếp!');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Gửi đơn thất bại');
    } finally {
      setSubmitting(false);
    }
  }

  if (table.isLoading) {
    return (
      <div className="flex justify-center py-20">
        <Spinner className="h-8 w-8" />
      </div>
    );
  }

  if (table.isError || !table.data) {
    return (
      <EmptyState
        title="Không tìm thấy bàn"
        description="Mã QR không hợp lệ hoặc bàn đã bị xoá. Vui lòng liên hệ nhân viên."
      />
    );
  }

  const t = table.data;
  const orders = tableOrders.data ?? [];

  return (
    <div className="mx-auto max-w-5xl pb-28">
      <Card className="mb-6 border-brand-200 bg-brand-50">
        <CardHeader className="flex-row items-center justify-between">
          <CardTitle className="flex items-center gap-2">
            <UtensilsCrossed className="h-5 w-5 text-brand-600" /> Bàn {t.number}
          </CardTitle>
          <Badge className="bg-white text-brand-700">{TABLE_STATUS_LABEL[t.status]}</Badge>
        </CardHeader>
        <CardContent className="text-sm text-slate-600">
          Chào mừng bạn! Chọn món và bấm <span className="font-semibold">Gửi đơn</span> để gọi món cho bàn này.
        </CardContent>
      </Card>

      {orders.length > 0 && (
        <section className="mb-6 space-y-3">
          <h2 className="text-lg font-semibold text-slate-900">Đơn của bàn {t.number}</h2>
          {orders.map((order) => (
            <Card key={order.id} className="border-emerald-200">
              <CardHeader className="flex-row items-center justify-between">
                <CardTitle className="text-base">
                  Đơn {order.id.slice(0, 8)}…
                  <span className="ml-2 text-xs font-normal text-slate-400">
                    {formatCurrency(order.totalAmount)}
                  </span>
                </CardTitle>
                <Badge className={ORDER_STATUS_COLOR[order.status]}>
                  {ORDER_STATUS_LABEL[order.status]}
                </Badge>
              </CardHeader>
              <CardContent className="space-y-2 text-sm">
                <ul className="divide-y divide-slate-100">
                  {order.items.map((it, i) => (
                    <li key={`${it.dishId}-${i}`} className="flex justify-between py-1.5">
                      <span className="text-slate-700">
                        {it.dishName} × {it.quantity}
                      </span>
                      <span className="text-slate-500">{formatCurrency(it.unitPrice * it.quantity)}</span>
                    </li>
                  ))}
                </ul>
                <div className="flex justify-between border-t border-slate-100 pt-2 font-semibold">
                  <span>Tổng cộng</span>
                  <span className="text-brand-600">{formatCurrency(order.totalAmount)}</span>
                </div>
              </CardContent>
            </Card>
          ))}
        </section>
      )}

      <div className="mb-4 flex flex-wrap gap-2">
        <Button
          variant={categoryId === 'all' ? 'primary' : 'outline'}
          size="sm"
          onClick={() => setCategoryId('all')}
        >
          Tất cả
        </Button>
        {(categories.data ?? []).map((c) => (
          <Button
            key={c.id}
            variant={categoryId === c.id ? 'primary' : 'outline'}
            size="sm"
            onClick={() => setCategoryId(c.id)}
          >
            {c.name}
          </Button>
        ))}
      </div>

      {dishes.isLoading ? (
        <div className="flex justify-center py-20">
          <Spinner className="h-8 w-8" />
        </div>
      ) : filtered.length === 0 ? (
        <EmptyState title="Chưa có món" description="Thực đơn đang được cập nhật." />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {filtered.map((dish) => (
            <DishCard
              key={dish.id}
              dish={dish}
              action={
                <Button size="sm" onClick={() => addToCart(dish)}>
                  <Plus className="h-4 w-4" /> Thêm
                </Button>
              }
            />
          ))}
        </div>
      )}

      {/* Giỏ hàng cố định dưới màn hình */}
      {itemCount > 0 && (
        <div className="fixed inset-x-0 bottom-0 z-40 border-t border-slate-200 bg-white/95 backdrop-blur">
          <div className="mx-auto max-w-5xl px-4 py-3">
            <div className="mb-2 max-h-40 space-y-1 overflow-y-auto">
              {lines.map((l) => (
                <div key={l.dish.id} className="flex items-center justify-between text-sm">
                  <span className="truncate text-slate-700">
                    {l.dish.name} · {formatCurrency(l.dish.price)}
                  </span>
                  <span className="flex items-center gap-2">
                    <Button size="sm" variant="ghost" onClick={() => changeQty(l.dish.id, -1)}>
                      <Minus className="h-4 w-4" />
                    </Button>
                    <span className="w-6 text-center font-medium">{l.quantity}</span>
                    <Button size="sm" variant="ghost" onClick={() => changeQty(l.dish.id, 1)}>
                      <Plus className="h-4 w-4" />
                    </Button>
                  </span>
                </div>
              ))}
            </div>
            <div className="flex items-center justify-between gap-3">
              <span className="flex items-center gap-2 font-semibold text-slate-800">
                <ShoppingCart className="h-4 w-4" /> {itemCount} món · {formatCurrency(total)}
              </span>
              <Button loading={submitting} onClick={submitOrder}>
                Gửi đơn
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* Trợ lý AI cho khách (chỉ khi đã quét QR tại bàn) */}
      <CustomerAiChat tableId={t.id} tableNumber={t.number} />
    </div>
  );
}