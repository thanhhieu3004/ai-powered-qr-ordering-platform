'use client';

import { useRouter } from 'next/navigation';
import { Copy, Download, QrCode, UtensilsCrossed } from 'lucide-react';
import { toast } from 'sonner';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/misc';
import { TABLE_STATUS_COLOR, TABLE_STATUS_LABEL } from '@/lib/constants';
import type { TableResponse } from '@/types/domain';

/**
 * Thẻ hiển thị một bàn kèm mã QR để khách/nhân viên quét trực tiếp từ màn hình.
 * Dùng trong trang thực đơn công khai để HR dễ test luồng gọi món.
 */
export function TableQrCard({ table }: { table: TableResponse }) {
  const router = useRouter();

  async function copyUrl() {
    try {
      await navigator.clipboard.writeText(table.qrCodeUrl);
      toast.success(`Đã copy link bàn ${table.number}`);
    } catch {
      toast.error('Copy thất bại, vui lòng copy thủ công.');
    }
  }

  function downloadQr() {
    const link = document.createElement('a');
    link.href = table.qrCodeImageUrl ?? `/api/tables/${table.id}/qr`;
    link.download = `qr-ban-${table.number}.png`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  }

  function openTable() {
    router.push(`/t/${table.qrCode}`);
  }

  return (
    <Card className="flex h-full flex-col">
      <CardHeader className="flex-row items-center justify-between gap-2">
        <CardTitle className="flex items-center gap-2">
          <UtensilsCrossed className="h-4 w-4 text-brand-600" />
          Bàn {table.number}
          <span className="text-xs font-normal text-slate-400">{table.capacity} chỗ</span>
        </CardTitle>
        <Badge className={TABLE_STATUS_COLOR[table.status]}>{TABLE_STATUS_LABEL[table.status]}</Badge>
      </CardHeader>
      <CardContent className="flex flex-1 flex-col items-center gap-3">
        <div className="flex h-44 w-44 items-center justify-center overflow-hidden rounded-lg border border-slate-100 bg-white">
          {table.qrCodeImageUrl ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img
              src={table.qrCodeImageUrl}
              alt={`QR bàn ${table.number}`}
              className="h-44 w-44"
            />
          ) : (
            <div className="flex h-full w-full items-center justify-center bg-slate-50 px-2 text-center text-xs text-slate-400">
              Chưa có ảnh QR
            </div>
          )}
        </div>

        <p className="w-full truncate text-center text-xs text-slate-400" title={table.qrCodeUrl}>
          {table.qrCodeUrl}
        </p>

        <div className="mt-auto flex w-full flex-wrap items-center gap-2">
          <Button size="sm" className="flex-1" onClick={openTable}>
            <QrCode className="h-4 w-4" /> Mở thực đơn
          </Button>
          <Button size="sm" variant="outline" onClick={copyUrl} title="Copy link gọi món">
            <Copy className="h-4 w-4" />
          </Button>
          <Button size="sm" variant="outline" onClick={downloadQr} title="Tải ảnh QR">
            <Download className="h-4 w-4" />
          </Button>
        </div>
      </CardContent>
    </Card>
  );
}
