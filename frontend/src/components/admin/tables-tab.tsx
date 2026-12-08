'use client';

import { useMemo, useState } from 'react';
import { Download, Pencil, Plus, QrCode, RefreshCw, Search, Trash2 } from 'lucide-react';
import { toast } from 'sonner';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label } from '@/components/ui/field';
import { Badge } from '@/components/ui/misc';
import { Modal } from '@/components/ui/modal';
import { ConfirmDialog } from '@/components/ui/confirm-dialog';
import {
  useAdminTables,
  useCreateTable,
  useDeleteTable,
  useRegenerateQr,
  useRegenerateQrImage,
  useUpdateTable,
} from '@/hooks/use-tables';
import { TABLE_STATUS_COLOR, TABLE_STATUS_LABEL } from '@/lib/constants';
import type { AdminTableResponse, CreateTableRequest, UpdateTableRequest } from '@/types/domain';

const DEFAULT_CAPACITY = 4;

export function TablesTab() {
  const [includeDeleted, setIncludeDeleted] = useState(false);
  const [search, setSearch] = useState('');
  const tables = useAdminTables(includeDeleted);

  const deleteTable = useDeleteTable();
  const regenerateQr = useRegenerateQr();

  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<AdminTableResponse | null>(null);
  const [qrTable, setQrTable] = useState<AdminTableResponse | null>(null);
  const [confirm, setConfirm] = useState<{
    table: AdminTableResponse;
    kind: 'delete' | 'regenerate';
  } | null>(null);

  const filtered = useMemo(() => {
    const list = tables.data ?? [];
    const q = search.trim().toLowerCase();
    if (!q) return list;
    return list.filter((t) => t.number.toLowerCase().includes(q));
  }, [tables.data, search]);

  function openCreate() {
    setEditing(null);
    setFormOpen(true);
  }

  function openEdit(table: AdminTableResponse) {
    setEditing(table);
    setFormOpen(true);
  }

  function runConfirm() {
    if (!confirm) return;
    if (confirm.kind === 'delete') {
      deleteTable.mutate(confirm.table.id, {
        onSuccess: () => {
          toast.success(`Đã xoá bàn ${confirm.table.number}`);
          setConfirm(null);
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Xoá bàn thất bại'),
      });
    } else {
      regenerateQr.mutate(confirm.table.id, {
        onSuccess: (updated) => {
          toast.success('Đã tạo mã QR mới');
          setQrTable(updated);
          setConfirm(null);
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Tạo QR thất bại'),
      });
    }
  }

  const pending = deleteTable.isPending || regenerateQr.isPending;

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader className="flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <CardTitle className="flex items-center gap-2">
            <QrCode className="h-4 w-4 text-brand-500" /> Bàn & mã QR ({filtered.length})
          </CardTitle>
          <div className="flex flex-wrap items-center gap-2">
            <label className="flex items-center gap-2 text-sm text-slate-600">
              <input
                type="checkbox"
                className="h-4 w-4 rounded border-slate-300"
                checked={includeDeleted}
                onChange={(e) => setIncludeDeleted(e.target.checked)}
              />
              Hiện bàn đã xoá
            </label>
            <div className="relative">
              <Search className="pointer-events-none absolute left-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <Input
                className="h-9 w-44 pl-8"
                placeholder="Tìm số bàn…"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
            <Button size="sm" onClick={openCreate}>
              <Plus className="h-4 w-4" /> Thêm bàn
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          {tables.isLoading ? (
            <p className="py-4 text-sm text-slate-400">Đang tải…</p>
          ) : filtered.length === 0 ? (
            <p className="py-4 text-sm text-slate-400">
              {tables.data?.length ? 'Không có bàn khớp tìm kiếm.' : 'Chưa có bàn. Bấm “Thêm bàn” để tạo.'}
            </p>
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {filtered.map((t) => (
                <TableCard
                  key={t.id}
                  table={t}
                  onEdit={() => openEdit(t)}
                  onShowQr={() => setQrTable(t)}
                  onRegenerate={() => setConfirm({ table: t, kind: 'regenerate' })}
                  onDelete={() => setConfirm({ table: t, kind: 'delete' })}
                />
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      {formOpen && (
        <TableFormModal
          table={editing}
          onClose={() => setFormOpen(false)}
        />
      )}

      {qrTable && (
        <QrModal
          table={qrTable}
          onClose={() => setQrTable(null)}
          onRegenerate={() => setConfirm({ table: qrTable, kind: 'regenerate' })}
          onUpdated={setQrTable}
        />
      )}

      <ConfirmDialog
        open={!!confirm}
        title={confirm?.kind === 'delete' ? 'Xoá bàn?' : 'Tạo mã QR mới?'}
        description={
          confirm?.kind === 'delete'
            ? `Bàn ${confirm?.table.number} sẽ bị ẩn khỏi hệ thống (xoá mềm). Lịch sử đơn được giữ lại.`
            : `Mã QR hiện tại của bàn ${confirm?.table.number} sẽ hết hiệu lực. Bạn cần in và dán mã mới.`
        }
        confirmLabel={confirm?.kind === 'delete' ? 'Xoá bàn' : 'Tạo QR mới'}
        danger={confirm?.kind === 'delete'}
        loading={pending}
        onConfirm={runConfirm}
        onClose={() => setConfirm(null)}
      />
    </div>
  );
}

function TableCard({
  table,
  onEdit,
  onShowQr,
  onRegenerate,
  onDelete,
}: {
  table: AdminTableResponse;
  onEdit: () => void;
  onShowQr: () => void;
  onRegenerate: () => void;
  onDelete: () => void;
}) {
  const deleted = !!table.deletedAt;
  return (
    <div className={`rounded-xl border p-4 ${deleted ? 'border-slate-200 bg-slate-50 opacity-75' : 'border-slate-200'}`}>
      <div className="mb-3 flex items-center justify-between">
        <span className="font-semibold text-slate-800">
          Bàn {table.number}
          <span className="ml-2 text-xs font-normal text-slate-400">{table.capacity} chỗ</span>
        </span>
        {deleted ? (
          <Badge className="bg-slate-200 text-slate-600">Đã xoá</Badge>
        ) : (
          <Badge className={TABLE_STATUS_COLOR[table.status]}>{TABLE_STATUS_LABEL[table.status]}</Badge>
        )}
      </div>

      <button
        type="button"
        onClick={onShowQr}
        className="mx-auto flex h-40 w-40 items-center justify-center overflow-hidden rounded-lg border border-slate-100 bg-white"
        title="Xem QR"
      >
        {table.qrCodeImageUrl ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={table.qrCodeImageUrl} alt={`QR bàn ${table.number}`} className="h-40 w-40" />
        ) : (
          <span className="text-xs text-slate-400">Xem QR</span>
        )}
      </button>

      <p className="mt-2 truncate text-center text-xs text-slate-400" title={table.qrCodeUrl}>
        {table.qrCodeUrl}
      </p>

      <div className="mt-3 grid grid-cols-2 gap-2">
        <Button variant="outline" size="sm" onClick={onShowQr} disabled={deleted}>
          <QrCode className="h-4 w-4" /> QR
        </Button>
        <Button variant="outline" size="sm" onClick={onEdit} disabled={deleted}>
          <Pencil className="h-4 w-4" /> Sửa
        </Button>
        <Button variant="outline" size="sm" onClick={onRegenerate} disabled={deleted}>
          <RefreshCw className="h-4 w-4" /> QR mới
        </Button>
        <Button variant="ghost" size="sm" onClick={onDelete} disabled={deleted}>
          <Trash2 className="h-4 w-4 text-rose-500" /> Xoá
        </Button>
      </div>
    </div>
  );
}

function TableFormModal({
  table,
  onClose,
}: {
  table: AdminTableResponse | null;
  onClose: () => void;
}) {
  const isEdit = !!table;
  const createTable = useCreateTable();
  const updateTable = useUpdateTable(table?.id ?? 0);

  const [number, setNumber] = useState(table?.number ?? '');
  const [capacity, setCapacity] = useState<number>(table?.capacity ?? DEFAULT_CAPACITY);

  const mutation = isEdit ? updateTable : createTable;

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const trimmed = number.trim();
    if (!trimmed) {
      toast.error('Nhập số bàn');
      return;
    }
    if (!capacity || capacity < 1) {
      toast.error('Sức chứa phải lớn hơn 0');
      return;
    }
    const body: CreateTableRequest | UpdateTableRequest = { number: trimmed, capacity };
    mutation.mutate(body, {
      onSuccess: () => {
        toast.success(isEdit ? `Đã cập nhật bàn ${trimmed}` : `Đã tạo bàn ${trimmed}`);
        onClose();
      },
      onError: (err) => toast.error(err instanceof Error ? err.message : 'Lưu bàn thất bại'),
    });
  }

  return (
    <Modal
      open
      onClose={onClose}
      title={isEdit ? `Sửa bàn ${table?.number}` : 'Thêm bàn mới'}
      footer={
        <>
          <Button variant="outline" onClick={onClose} disabled={mutation.isPending}>
            Huỷ
          </Button>
          <Button form="table-form" type="submit" loading={mutation.isPending}>
            {isEdit ? 'Lưu' : 'Tạo bàn'}
          </Button>
        </>
      }
    >
      <form id="table-form" onSubmit={submit} className="space-y-3">
        <div>
          <Label htmlFor="table-number">Số bàn</Label>
          <Input
            id="table-number"
            value={number}
            onChange={(e) => setNumber(e.target.value)}
            placeholder="VD: B01"
            autoFocus
          />
        </div>
        <div>
          <Label htmlFor="table-capacity">Sức chứa (số chỗ)</Label>
          <Input
            id="table-capacity"
            type="number"
            min={1}
            max={99}
            value={capacity}
            onChange={(e) => setCapacity(Number(e.target.value))}
          />
        </div>
      </form>
    </Modal>
  );
}

function QrModal({
  table,
  onClose,
  onRegenerate,
  onUpdated,
}: {
  table: AdminTableResponse;
  onClose: () => void;
  onRegenerate: () => void;
  onUpdated: (table: AdminTableResponse) => void;
}) {
  const regenerateImage = useRegenerateQrImage();

  function refreshImage() {
    regenerateImage.mutate(table.id, {
      onSuccess: (updated) => {
        toast.success('Đã làm mới ảnh QR');
        onUpdated(updated);
      },
      onError: (err) => toast.error(err instanceof Error ? err.message : 'Làm mới ảnh QR thất bại'),
    });
  }

  return (
    <Modal
      open
      onClose={onClose}
      title={`Mã QR bàn ${table.number}`}
      footer={
        <>
          <Button variant="outline" onClick={onClose}>
            Đóng
          </Button>
          <Button variant="outline" loading={regenerateImage.isPending} onClick={refreshImage}>
            <RefreshCw className="h-4 w-4" /> Làm mới ảnh
          </Button>
          <Button onClick={onRegenerate}>
            <QrCode className="h-4 w-4" /> Tạo QR mới
          </Button>
        </>
      }
    >
      <div className="flex flex-col items-center gap-3">
        {table.qrCodeImageUrl ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img
            src={table.qrCodeImageUrl}
            alt={`QR bàn ${table.number}`}
            className="h-64 w-64 rounded-lg border border-slate-100"
          />
        ) : (
          <div className="flex h-64 w-64 items-center justify-center rounded-lg bg-slate-50 text-sm text-slate-400">
            Chưa có ảnh QR
          </div>
        )}
        <p className="max-w-full break-all text-center text-xs text-slate-500">{table.qrCodeUrl}</p>
        <a
          href={table.qrCodeImageUrl ?? `/api/tables/${table.id}/qr`}
          download={`qr-ban-${table.number}.png`}
          className="w-full"
        >
          <Button variant="outline" size="sm" className="w-full">
            <Download className="h-4 w-4" /> Tải ảnh QR
          </Button>
        </a>
      </div>
    </Modal>
  );
}