'use client';

import { useMemo, useState } from 'react';
import { QrCode, RefreshCw, Search } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/field';
import { EmptyState, Spinner } from '@/components/ui/misc';
import { TableQrCard } from '@/components/table-qr-card';
import { useTables } from '@/hooks/use-tables';
import { TABLE_STATUS_LABEL } from '@/lib/constants';
import type { TableStatus } from '@/types/domain';

const STATUS_OPTIONS: TableStatus[] = ['EMPTY', 'ORDERING', 'PAID', 'CANCELLED'];

/**
 * Danh sách bàn kèm mã QR để quét trực tiếp, kèm tìm kiếm/lọc trạng thái.
 * Hiển thị cho mọi người dùng (đã đăng nhập hoặc chưa) — dùng cho HR test nhanh.
 */
export function TableQrList() {
  const tables = useTables();
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState<TableStatus | 'all'>('all');

  const filtered = useMemo(() => {
    const list = tables.data ?? [];
    const q = search.trim().toLowerCase();
    return list.filter((t) => {
      if (status !== 'all' && t.status !== status) return false;
      if (!q) return true;
      return t.number.toLowerCase().includes(q);
    });
  }, [tables.data, search, status]);

  const total = tables.data?.length ?? 0;

  return (
    <section id="ban-va-qr" className="mt-10 scroll-mt-24">
      <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="flex items-center gap-2 text-lg font-semibold text-slate-900">
            <QrCode className="h-5 w-5 text-brand-600" /> Danh sách bàn & mã QR
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Quét mã để mở thực đơn gọi món tại bàn. Dành cho khách và HR test nhanh.
          </p>
        </div>
        <Button
          variant="outline"
          size="sm"
          onClick={() => tables.refetch()}
          loading={tables.isFetching}
        >
          <RefreshCw className="h-4 w-4" /> Làm mới
        </Button>
      </div>

      {tables.isLoading ? (
        <div className="flex justify-center py-16">
          <Spinner className="h-8 w-8" />
        </div>
      ) : tables.isError ? (
        <EmptyState
          title="Không tải được danh sách bàn"
          description="Vui lòng kiểm tra kết nối tới order-service rồi thử lại."
        />
      ) : total === 0 ? (
        <EmptyState
          title="Chưa có bàn"
          description="Quản trị cần tạo bàn và mã QR trước khi khách có thể quét."
        />
      ) : (
        <>
          <div className="mb-4 flex flex-wrap items-center gap-2">
            <div className="relative">
              <Search className="pointer-events-none absolute left-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <Input
                className="h-9 w-52 pl-8"
                placeholder="Tìm số bàn…"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
            <Button
              variant={status === 'all' ? 'primary' : 'outline'}
              size="sm"
              onClick={() => setStatus('all')}
            >
              Tất cả
            </Button>
            {STATUS_OPTIONS.map((s) => (
              <Button
                key={s}
                variant={status === s ? 'primary' : 'outline'}
                size="sm"
                onClick={() => setStatus(s)}
              >
                {TABLE_STATUS_LABEL[s]}
              </Button>
            ))}
            <span className="ml-auto text-sm text-slate-500">
              {filtered.length}/{total} bàn
            </span>
          </div>

          {filtered.length === 0 ? (
            <EmptyState
              title="Không có bàn phù hợp"
              description="Thử đổi từ khoá tìm kiếm hoặc bộ lọc trạng thái."
            />
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
              {filtered.map((table) => (
                <TableQrCard key={table.id} table={table} />
              ))}
            </div>
          )}
        </>
      )}
    </section>
  );
}
