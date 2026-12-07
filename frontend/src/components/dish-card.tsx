'use client';

import Link from 'next/link';
import type { Dish } from '@/types/domain';
import { formatCurrency } from '@/lib/format';
import { Card, CardContent } from '@/components/ui/card';
import { Badge } from '@/components/ui/misc';

export function DishCard({ dish, action }: { dish: Dish; action?: React.ReactNode }) {
  return (
    <Card className="flex h-full flex-col">
      <CardContent className="flex flex-1 flex-col gap-2 p-4">
        <div className="flex items-start justify-between gap-2">
          <Link
            href={`/menu/${dish.id}`}
            className="font-semibold text-slate-900 hover:text-brand-600"
          >
            {dish.name}
          </Link>
          <span className="whitespace-nowrap font-semibold text-brand-600">
            {formatCurrency(dish.price)}
          </span>
        </div>
        {dish.description && (
          <p className="line-clamp-2 text-sm text-slate-500">{dish.description}</p>
        )}
        <div className="flex flex-wrap gap-1">
          {dish.allergens?.map((a) => (
            <Badge key={a} className="bg-amber-100 text-amber-700">
              ⚠ {a}
            </Badge>
          ))}
          {!dish.active && <Badge className="bg-rose-100 text-rose-700">Ngưng bán</Badge>}
        </div>
        <div className="mt-auto flex items-center justify-between gap-2 pt-2 text-xs text-slate-400">
          <span>
            Tồn: {dish.stock}
            {dish.promoStock > 0 ? ` · KM: ${dish.promoStock}` : ''}
          </span>
          {action}
        </div>
      </CardContent>
    </Card>
  );
}
