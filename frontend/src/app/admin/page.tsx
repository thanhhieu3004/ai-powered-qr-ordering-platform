'use client';

import { useState } from 'react';
import { Database, Plus, Trash2 } from 'lucide-react';
import { toast } from 'sonner';
import { RequireAuth } from '@/components/require-auth';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label, Textarea } from '@/components/ui/field';
import { Badge, PageHeader } from '@/components/ui/misc';
import {
  useCategories,
  useCombos,
  useCreateCategory,
  useCreateCombo,
  useCreateDish,
  useDeleteDish,
  useDishes,
  useSyncEmbedding,
} from '@/hooks/use-menu';
import { TablesTab } from '@/components/admin/tables-tab';
import { formatCurrency } from '@/lib/format';
import type { DishRequest } from '@/types/domain';

type Tab = 'dishes' | 'categories' | 'combos' | 'tables';

const TABS: { key: Tab; label: string }[] = [
  { key: 'dishes', label: 'Món' },
  { key: 'categories', label: 'Danh mục' },
  { key: 'combos', label: 'Combo' },
  { key: 'tables', label: 'Bàn & QR' },
];

function AdminContent() {
  const [tab, setTab] = useState<Tab>('dishes');

  return (
    <div>
      <PageHeader title="Quản trị" description="Quản lý thực đơn, danh mục, combo và bàn ăn (kèm mã QR)." />

      <div className="mb-4 flex gap-2">
        {TABS.map((t) => (
          <Button
            key={t.key}
            variant={tab === t.key ? 'primary' : 'outline'}
            size="sm"
            onClick={() => setTab(t.key)}
          >
            {t.label}
          </Button>
        ))}
      </div>

      {tab === 'dishes' && <DishesTab />}
      {tab === 'categories' && <CategoriesTab />}
      {tab === 'combos' && <CombosTab />}
      {tab === 'tables' && <TablesTab />}
    </div>
  );
}

function DishesTab() {
  const dishes = useDishes();
  const categories = useCategories();
  const createDish = useCreateDish();
  const deleteDish = useDeleteDish();
  const sync = useSyncEmbedding();

  const [form, setForm] = useState({
    name: '',
    price: 0,
    categoryId: '',
    description: '',
    stock: 0,
    promoStock: 0,
    allergens: '',
  });

  function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!form.name.trim()) {
      toast.error('Nhập tên món');
      return;
    }
    const body: DishRequest = {
      name: form.name.trim(),
      price: Number(form.price),
      categoryId: form.categoryId ? Number(form.categoryId) : null,
      description: form.description.trim() || null,
      stock: Number(form.stock),
      promoStock: Number(form.promoStock),
      allergens: form.allergens
        .split(',')
        .map((a) => a.trim())
        .filter(Boolean),
    };
    createDish.mutate(body, {
      onSuccess: () => {
        toast.success('Đã thêm món');
        setForm({ name: '', price: 0, categoryId: '', description: '', stock: 0, promoStock: 0, allergens: '' });
      },
      onError: (err) => toast.error(err instanceof Error ? err.message : 'Thêm món thất bại'),
    });
  }

  return (
    <div className="space-y-6">
      <Card>
        <CardHeader className="flex-row items-center justify-between">
          <CardTitle>Thêm món mới</CardTitle>
          <Button
            variant="outline"
            size="sm"
            loading={sync.isPending}
            onClick={() =>
              sync.mutate(undefined, {
                onSuccess: (r) => toast.success(`Đã sync embedding (${r.processed} món, AI=${r.embeddingEnabled})`),
                onError: (err) => toast.error(err instanceof Error ? err.message : 'Sync thất bại'),
              })
            }
          >
            <Database className="h-4 w-4" /> Sync embedding
          </Button>
        </CardHeader>
        <CardContent>
          <form onSubmit={submit} className="grid gap-3 sm:grid-cols-2">
            <div>
              <Label>Tên món</Label>
              <Input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </div>
            <div>
              <Label>Giá (VND)</Label>
              <Input
                type="number"
                min={0}
                value={form.price}
                onChange={(e) => setForm({ ...form, price: Number(e.target.value) })}
              />
            </div>
            <div>
              <Label>Danh mục</Label>
              <select
                className="h-10 w-full rounded-lg border border-slate-300 bg-white px-3 text-sm"
                value={form.categoryId}
                onChange={(e) => setForm({ ...form, categoryId: e.target.value })}
              >
                <option value="">— Không —</option>
                {(categories.data ?? []).map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <Label>Dị ứng (phân cách dấu phẩy)</Label>
              <Input
                value={form.allergens}
                onChange={(e) => setForm({ ...form, allergens: e.target.value })}
                placeholder="đậu phộng, hải sản"
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label>Tồn kho</Label>
                <Input
                  type="number"
                  min={0}
                  value={form.stock}
                  onChange={(e) => setForm({ ...form, stock: Number(e.target.value) })}
                />
              </div>
              <div>
                <Label>KM</Label>
                <Input
                  type="number"
                  min={0}
                  value={form.promoStock}
                  onChange={(e) => setForm({ ...form, promoStock: Number(e.target.value) })}
                />
              </div>
            </div>
            <div className="sm:col-span-2">
              <Label>Mô tả</Label>
              <Textarea
                rows={2}
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
              />
            </div>
            <div className="sm:col-span-2">
              <Button type="submit" loading={createDish.isPending}>
                <Plus className="h-4 w-4" /> Thêm món
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Danh sách món ({dishes.data?.length ?? 0})</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-slate-100 text-left text-xs uppercase text-slate-400">
                  <th className="py-2">Tên</th>
                  <th className="py-2">Giá</th>
                  <th className="py-2 text-center">Tồn / KM</th>
                  <th className="py-2">Dị ứng</th>
                  <th className="py-2"></th>
                </tr>
              </thead>
              <tbody>
                {(dishes.data ?? []).map((d) => (
                  <tr key={d.id} className="border-b border-slate-50">
                    <td className="py-2">
                      <span className="text-slate-800">{d.name}</span>
                      {!d.active && <Badge className="ml-2 bg-rose-100 text-rose-700">Ngưng</Badge>}
                    </td>
                    <td className="py-2 text-slate-600">{formatCurrency(d.price)}</td>
                    <td className="py-2 text-center text-slate-500">
                      {d.stock} / {d.promoStock}
                    </td>
                    <td className="py-2 text-xs text-slate-400">{d.allergens.join(', ') || '—'}</td>
                    <td className="py-2 text-right">
                      <Button
                        variant="ghost"
                        size="sm"
                        onClick={() =>
                          deleteDish.mutate(d.id, {
                            onSuccess: () => toast.success('Đã xoá món'),
                            onError: (err) => toast.error(err instanceof Error ? err.message : 'Xoá thất bại'),
                          })
                        }
                      >
                        <Trash2 className="h-4 w-4 text-rose-500" />
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {(dishes.data ?? []).length === 0 && (
              <p className="py-4 text-center text-sm text-slate-400">Chưa có món.</p>
            )}
          </div>
        </CardContent>
      </Card>
    </div>
  );
}

function CategoriesTab() {
  const categories = useCategories();
  const create = useCreateCategory();
  const [form, setForm] = useState({ name: '', description: '', displayOrder: 0 });

  function submit(e: React.FormEvent) {
    e.preventDefault();
    create.mutate(
      { name: form.name.trim(), description: form.description.trim() || null, displayOrder: Number(form.displayOrder) },
      {
        onSuccess: () => {
          toast.success('Đã thêm danh mục');
          setForm({ name: '', description: '', displayOrder: 0 });
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Thêm thất bại'),
      },
    );
  }

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <Card>
        <CardHeader>
          <CardTitle>Thêm danh mục</CardTitle>
        </CardHeader>
        <CardContent>
          <form onSubmit={submit} className="space-y-3">
            <div>
              <Label>Tên</Label>
              <Input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </div>
            <div>
              <Label>Mô tả</Label>
              <Input value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
            </div>
            <div>
              <Label>Thứ tự</Label>
              <Input
                type="number"
                value={form.displayOrder}
                onChange={(e) => setForm({ ...form, displayOrder: Number(e.target.value) })}
              />
            </div>
            <Button type="submit" loading={create.isPending}>
              <Plus className="h-4 w-4" /> Thêm
            </Button>
          </form>
        </CardContent>
      </Card>
      <Card>
        <CardHeader>
          <CardTitle>Danh mục ({categories.data?.length ?? 0})</CardTitle>
        </CardHeader>
        <CardContent>
          <ul className="divide-y divide-slate-100">
            {(categories.data ?? []).map((c) => (
              <li key={c.id} className="flex items-center justify-between py-2 text-sm">
                <span className="text-slate-700">{c.name}</span>
                <span className="text-xs text-slate-400">#{c.displayOrder}</span>
              </li>
            ))}
          </ul>
          {(categories.data ?? []).length === 0 && (
            <p className="py-4 text-sm text-slate-400">Chưa có danh mục.</p>
          )}
        </CardContent>
      </Card>
    </div>
  );
}

function CombosTab() {
  const combos = useCombos();
  const create = useCreateCombo();
  const [form, setForm] = useState({ name: '', description: '', discountPercent: 10 });

  function submit(e: React.FormEvent) {
    e.preventDefault();
    create.mutate(
      { name: form.name.trim(), description: form.description.trim() || null, discountPercent: Number(form.discountPercent) },
      {
        onSuccess: () => {
          toast.success('Đã thêm combo');
          setForm({ name: '', description: '', discountPercent: 10 });
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Thêm thất bại'),
      },
    );
  }

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <Card>
        <CardHeader>
          <CardTitle>Thêm combo</CardTitle>
        </CardHeader>
        <CardContent>
          <form onSubmit={submit} className="space-y-3">
            <div>
              <Label>Tên combo</Label>
              <Input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </div>
            <div>
              <Label>Mô tả</Label>
              <Input value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
            </div>
            <div>
              <Label>Giảm giá (%)</Label>
              <Input
                type="number"
                min={0}
                max={100}
                value={form.discountPercent}
                onChange={(e) => setForm({ ...form, discountPercent: Number(e.target.value) })}
              />
            </div>
            <Button type="submit" loading={create.isPending}>
              <Plus className="h-4 w-4" /> Thêm combo
            </Button>
          </form>
        </CardContent>
      </Card>
      <Card>
        <CardHeader>
          <CardTitle>Combo ({combos.data?.length ?? 0})</CardTitle>
        </CardHeader>
        <CardContent>
          <ul className="divide-y divide-slate-100">
            {(combos.data ?? []).map((c) => (
              <li key={c.id} className="flex items-center justify-between py-2 text-sm">
                <span className="text-slate-700">{c.name}</span>
                <Badge className="bg-rose-100 text-rose-700">-{c.discountPercent}%</Badge>
              </li>
            ))}
          </ul>
          {(combos.data ?? []).length === 0 && <p className="py-4 text-sm text-slate-400">Chưa có combo.</p>}
        </CardContent>
      </Card>
    </div>
  );
}

export default function AdminPage() {
  return (
    <RequireAuth roles={['ADMIN']}>
      <AdminContent />
    </RequireAuth>
  );
}
