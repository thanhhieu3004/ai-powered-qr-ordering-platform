'use client';

import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { Suspense } from 'react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';

function ReturnContent() {
  const params = useSearchParams();
  const entries = Array.from(params.entries());
  const success =
    params.get('vnp_ResponseCode') === '00' ||
    params.get('resultCode') === '0' ||
    params.get('status') === 'SUCCESS';

  return (
    <div className="mx-auto max-w-xl">
      <Card>
        <CardHeader>
          <CardTitle className="text-lg">
            {success ? '✅ Thanh toán thành công' : 'Kết quả thanh toán'}
          </CardTitle>
        </CardHeader>
        <CardContent className="space-y-4">
          <p className="text-sm text-slate-500">
            Đây là trang nhận callback/return từ cổng thanh toán (VNPay / MoMo). Trạng thái cuối cùng của
            giao dịch được xác nhận qua IPN ở backend.
          </p>
          {entries.length === 0 ? (
            <p className="text-sm text-slate-400">Không có tham số trả về.</p>
          ) : (
            <dl className="divide-y divide-slate-100 rounded-lg border border-slate-200 text-sm">
              {entries.map(([k, v]) => (
                <div key={k} className="flex justify-between gap-4 px-3 py-2">
                  <dt className="font-mono text-xs text-slate-500">{k}</dt>
                  <dd className="truncate text-slate-800">{v}</dd>
                </div>
              ))}
            </dl>
          )}
          <Link href="/orders">
            <Button variant="outline">Về danh sách đơn</Button>
          </Link>
        </CardContent>
      </Card>
    </div>
  );
}

export default function PaymentReturnPage() {
  return (
    <Suspense fallback={null}>
      <ReturnContent />
    </Suspense>
  );
}
