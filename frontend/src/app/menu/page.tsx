'use client';

import { useMemo, useState } from 'react';
import { QrCode, Search, Sparkles } from 'lucide-react';
import { toast } from 'sonner';
import { PageHeader, EmptyState, Spinner } from '@/components/ui/misc';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label } from '@/components/ui/field';
import { DishCard } from '@/components/dish-card';
import { TableQrList } from '@/components/table-qr-list';
import { useCategories, useCombos, useDishes, useRagSearch } from '@/hooks/use-menu';
import type { Dish } from '@/types/domain';

export default function MenuPage() {
  const dishes = useDishes();
  const categories = useCategories();
  const combos = useCombos();
  const rag = useRagSearch();

  const [categoryId, setCategoryId] = useState<number | 'all'>('all');
  const [query, setQuery] = useState('');
  const [allergies, setAllergies] = useState('');
  const [results, setResults] = useState<Dish[] | null>(null);

  const categoryName = useMemo(() => {
    const map = new Map<number, string>();
    (categories.data ?? []).forEach((c) => map.set(c.id, c.name));
    return map;
  }, [categories.data]);

  const filtered = useMemo(() => {
    const list = dishes.data ?? [];
    if (categoryId === 'all') return list;
    return list.filter((d) => d.categoryId === categoryId);
  }, [dishes.data, categoryId]);

  function runSearch(e: React.FormEvent) {
    e.preventDefault();
    if (!query.trim()) {
      setResults(null);
      return;
    }
    rag.mutate(
      { query: query.trim(), allergies: allergies.trim() ? [allergies.trim()] : [] },
      {
        onSuccess: (data) => setResults(data),
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Tìm kiếm thất bại'),
      },
    );
  }

  const shown = results ?? filtered;

  return (
    <div>
      <PageHeader
        title="Thực đơn"
        description="Xem món, combo và tìm món theo mô tả tự nhiên (pgvector RAG)."
      />

      <Card className="mb-6 border-brand-200 bg-brand-50">
        <CardContent className="flex flex-wrap items-center gap-3 p-4 text-sm text-slate-600">
          <QrCode className="h-5 w-5 shrink-0 text-brand-600" />
          <span className="flex-1">
            Bạn đang xem thực đơn ở chế độ chỉ xem. Để{' '}
            <span className="font-semibold text-brand-700">gọi món và xem đơn của bàn</span>, hãy quét mã QR
            trên bàn — hoặc chọn bàn ở{' '}
            <a href="#ban-va-qr" className="font-semibold text-brand-700 underline">
              danh sách bàn &amp; mã QR
            </a>{' '}
            bên dưới.
          </span>
        </CardContent>
      </Card>

      <Card className="mb-6">
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-brand-500" /> Tìm món bằng AI
          </CardTitle>
        </CardHeader>
        <CardContent>
          <form onSubmit={runSearch} className="grid gap-3 sm:grid-cols-[2fr_1fr_auto] sm:items-end">
            <div>
              <Label htmlFor="q">Mô tả món</Label>
              <Input
                id="q"
                placeholder="VD: món chay không cay dưới 100k"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
              />
            </div>
            <div>
              <Label htmlFor="allergy">Dị ứng cần tránh</Label>
              <Input
                id="allergy"
                placeholder="VD: đậu phộng"
                value={allergies}
                onChange={(e) => setAllergies(e.target.value)}
              />
            </div>
            <Button type="submit" loading={rag.isPending}>
              <Search className="h-4 w-4" /> Tìm
            </Button>
          </form>
          {results && (
            <div className="mt-3 flex items-center gap-2 text-sm text-slate-500">
              <span>Kết quả RAG ({results.length})</span>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  setResults(null);
                  setQuery('');
                }}
              >
                Xoá kết quả
              </Button>
            </div>
          )}
        </CardContent>
      </Card>

      {!results && (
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
      )}

      {dishes.isLoading ? (
        <div className="flex justify-center py-20">
          <Spinner className="h-8 w-8" />
        </div>
      ) : shown.length === 0 ? (
        <EmptyState
          title="Chưa có món phù hợp"
          description="Thử từ khoá khác hoặc chạy seed menu ở service menu-review."
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
          {shown.map((dish) => (
            <DishCard
              key={dish.id}
              dish={dish}
              action={
                dish.categoryId !== null && categoryName.size > 0 ? (
                  <span className="text-slate-400">{categoryName.get(dish.categoryId) ?? ''}</span>
                ) : null
              }
            />
          ))}
        </div>
      )}

      {(combos.data ?? []).length > 0 && (
        <section className="mt-10">
          <h2 className="mb-4 text-lg font-semibold text-slate-900">Combo ưu đãi</h2>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {combos.data!.map((combo) => (
              <Card key={combo.id}>
                <CardHeader className="flex-row items-center justify-between">
                  <CardTitle>{combo.name}</CardTitle>
                  <span className="rounded-full bg-rose-100 px-2 py-0.5 text-xs font-semibold text-rose-600">
                    -{combo.discountPercent}%
                  </span>
                </CardHeader>
                <CardContent>
                  <p className="text-sm text-slate-500">{combo.description ?? 'Combo tiết kiệm'}</p>
                  <p className="mt-2 text-xs text-slate-400">{combo.items.length} món</p>
                </CardContent>
              </Card>
            ))}
          </div>
        </section>
      )}

      <TableQrList />
    </div>
  );
}
