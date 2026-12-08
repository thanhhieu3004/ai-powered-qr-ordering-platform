'use client';

import Link from 'next/link';
import { useParams } from 'next/navigation';
import { ArrowLeft, QrCode } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge, EmptyState, Spinner } from '@/components/ui/misc';
import { useDish } from '@/hooks/use-menu';
import { formatCurrency } from '@/lib/format';

export default function DishDetailPage() {
  const params = useParams<{ id: string }>();
  const dishId = params.id;
  const dish = useDish(dishId);

  return (
    <div className="mx-auto max-w-3xl">
      <Link href="/menu" className="mb-4 inline-flex items-center gap-1 text-sm text-slate-500 hover:text-brand-600">
        <ArrowLeft className="h-4 w-4" /> Về thực đơn
      </Link>

      {dish.isLoading ? (
        <div className="flex justify-center py-20">
          <Spinner className="h-8 w-8" />
        </div>
      ) : dish.isError || !dish.data ? (
        <EmptyState title="Không tìm thấy món" />
      ) : (
        <>
          <Card>
            <CardHeader className="flex-row items-start justify-between">
              <div>
                <CardTitle className="text-xl">{dish.data.name}</CardTitle>
                <p className="mt-1 text-sm text-slate-500">{dish.data.description ?? '—'}</p>
              </div>
              <span className="whitespace-nowrap text-lg font-bold text-brand-600">
                {formatCurrency(dish.data.price)}
              </span>
            </CardHeader>
            <CardContent className="flex flex-wrap items-center gap-2 text-sm text-slate-500">
              <Badge className="bg-slate-100 text-slate-700">Tồn: {dish.data.stock}</Badge>
              {dish.data.promoStock > 0 && (
                <Badge className="bg-rose-100 text-rose-700">Khuyến mãi: {dish.data.promoStock}</Badge>
              )}
              {dish.data.allergens.map((a) => (
                <Badge key={a} className="bg-amber-100 text-amber-700">
                  ⚠ {a}
                </Badge>
              ))}
            </CardContent>
          </Card>

          <Card className="mt-6 border-brand-200 bg-brand-50">
            <CardContent className="flex items-center gap-3 p-4 text-sm text-slate-600">
              <QrCode className="h-5 w-5 shrink-0 text-brand-600" />
              <span>
                Đây là trang xem món. Để gọi món và theo dõi đơn của bàn, vui lòng{' '}
                <span className="font-semibold text-brand-700">quét mã QR trên bàn</span>.
              </span>
            </CardContent>
          </Card>
        </>
      )}
    </div>
  );
}