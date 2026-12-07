'use client';

import Link from 'next/link';
import { useParams } from 'next/navigation';
import { useState } from 'react';
import { ArrowLeft, Star } from 'lucide-react';
import { toast } from 'sonner';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label, Textarea } from '@/components/ui/field';
import { Badge, EmptyState, Spinner } from '@/components/ui/misc';
import { useCreateReview, useDish, useReviews } from '@/hooks/use-menu';
import { SENTIMENT_LABEL } from '@/lib/constants';
import { formatCurrency, formatDateTime } from '@/lib/format';
import type { Sentiment } from '@/types/domain';

const SENTIMENT_COLOR: Record<Sentiment, string> = {
  POSITIVE: 'bg-emerald-100 text-emerald-700',
  NEGATIVE: 'bg-rose-100 text-rose-700',
  NEUTRAL: 'bg-slate-100 text-slate-700',
};

export default function DishDetailPage() {
  const params = useParams<{ id: string }>();
  const dishId = params.id;
  const dish = useDish(dishId);
  const reviews = useReviews(dishId);
  const createReview = useCreateReview(dishId);

  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [phone, setPhone] = useState('');

  function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!phone.trim()) {
      toast.error('Vui lòng nhập số điện thoại');
      return;
    }
    createReview.mutate(
      { customerPhone: phone.trim(), rating, comment: comment.trim() || null },
      {
        onSuccess: () => {
          toast.success('Cảm ơn bạn đã đánh giá!');
          setComment('');
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Gửi đánh giá thất bại'),
      },
    );
  }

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

          <Card className="mt-6">
            <CardHeader>
              <CardTitle>Đánh giá ({reviews.data?.length ?? 0})</CardTitle>
            </CardHeader>
            <CardContent className="space-y-4">
              <form onSubmit={submit} className="space-y-3 rounded-lg bg-slate-50 p-4">
                <div className="flex items-center gap-3">
                  <Label className="mb-0">Chấm điểm</Label>
                  <div className="flex gap-1">
                    {[1, 2, 3, 4, 5].map((n) => (
                      <button
                        key={n}
                        type="button"
                        onClick={() => setRating(n)}
                        aria-label={`${n} sao`}
                      >
                        <Star
                          className={
                            n <= rating ? 'h-5 w-5 fill-amber-400 text-amber-400' : 'h-5 w-5 text-slate-300'
                          }
                        />
                      </button>
                    ))}
                  </div>
                </div>
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <Label htmlFor="phone">Số điện thoại</Label>
                    <Input
                      id="phone"
                      value={phone}
                      onChange={(e) => setPhone(e.target.value)}
                      placeholder="09xx..."
                    />
                  </div>
                </div>
                <div>
                  <Label htmlFor="comment">Nhận xét</Label>
                  <Textarea
                    id="comment"
                    rows={2}
                    value={comment}
                    onChange={(e) => setComment(e.target.value)}
                    placeholder="Món ngon, phục vụ nhanh..."
                  />
                </div>
                <Button type="submit" loading={createReview.isPending}>
                  Gửi đánh giá
                </Button>
              </form>

              {reviews.isLoading ? (
                <Spinner />
              ) : (reviews.data ?? []).length === 0 ? (
                <p className="text-sm text-slate-500">Chưa có đánh giá nào.</p>
              ) : (
                <ul className="divide-y divide-slate-100">
                  {reviews.data!.map((r) => (
                    <li key={r.id} className="py-3">
                      <div className="flex items-center justify-between gap-2">
                        <span className="flex items-center gap-1 text-sm font-medium text-slate-700">
                          {r.rating}
                          <Star className="h-4 w-4 fill-amber-400 text-amber-400" />
                        </span>
                        {r.sentiment && (
                          <Badge className={SENTIMENT_COLOR[r.sentiment]}>
                            {SENTIMENT_LABEL[r.sentiment]}
                          </Badge>
                        )}
                      </div>
                      {r.comment && <p className="mt-1 text-sm text-slate-600">{r.comment}</p>}
                      <p className="mt-1 text-xs text-slate-400">
                        {r.customerPhone} · {formatDateTime(r.createdAt)}
                      </p>
                    </li>
                  ))}
                </ul>
              )}
            </CardContent>
          </Card>
        </>
      )}
    </div>
  );
}
