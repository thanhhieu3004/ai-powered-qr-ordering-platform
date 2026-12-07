'use client';

import { useEffect, useMemo, useState } from 'react';
import { CalendarClock, CheckCircle2 } from 'lucide-react';
import { toast } from 'sonner';
import { RequireAuth } from '@/components/require-auth';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input, Label, Textarea } from '@/components/ui/field';
import { Badge, PageHeader, Spinner } from '@/components/ui/misc';
import {
  useAvailableTables,
  useBookingAction,
  useCreateBooking,
} from '@/hooks/use-bookings';
import { apiUrl, idempotencyKey } from '@/lib/api';
import { openSse } from '@/lib/sse';
import { BOOKING_STATUS_COLOR, BOOKING_STATUS_LABEL } from '@/lib/constants';
import { formatDateTime, toDateTimeLocalValue, toInstant } from '@/lib/format';
import { track } from '@/lib/tracked';
import type { AvailableTable, Booking, StatusUpdate } from '@/types/domain';

function BookingContent() {
  const now = useMemo(() => new Date(Date.now() + 60 * 60 * 1000), []);
  const later = useMemo(() => new Date(Date.now() + 3 * 60 * 60 * 1000), []);
  const [start, setStart] = useState(toDateTimeLocalValue(now));
  const [end, setEnd] = useState(toDateTimeLocalValue(later));
  const [partySize, setPartySize] = useState(4);
  const [customerName, setCustomerName] = useState('');
  const [customerPhone, setCustomerPhone] = useState('');
  const [note, setNote] = useState('');

  const [search, setSearch] = useState<{ startTime: string; endTime: string; partySize: number } | null>(
    null,
  );
  const [selected, setSelected] = useState<AvailableTable | null>(null);
  const [booking, setBooking] = useState<Booking | null>(null);

  const available = useAvailableTables(search);
  const createBooking = useCreateBooking();
  const bookingAction = useBookingAction();

  function doSearch(e: React.FormEvent) {
    e.preventDefault();
    setSelected(null);
    const s = new Date(start);
    const en = new Date(end);
    if (en <= s) {
      toast.error('Giờ kết thúc phải sau giờ bắt đầu');
      return;
    }
    setSearch({ startTime: toInstant(s), endTime: toInstant(en), partySize });
  }

  function submitBooking() {
    const s = new Date(start);
    const en = new Date(end);
    createBooking.mutate(
      {
        body: {
          tableId: selected!.id,
          customerName: customerName.trim(),
          customerPhone: customerPhone.trim(),
          partySize,
          startTime: toInstant(s),
          endTime: toInstant(en),
          note: note.trim() || null,
        },
        idempotencyKey: idempotencyKey(),
      },
      {
        onSuccess: (data) => {
          setBooking(data);
          track({ id: data.id, kind: 'booking', label: `Bàn ${selected!.number}`, createdAt: new Date().toISOString() });
          toast.success('Đặt bàn thành công!');
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Đặt bàn thất bại'),
      },
    );
  }

  function act(id: string, action: 'checkin' | 'cancel') {
    bookingAction.mutate(
      { id, action },
      {
        onSuccess: (data) => {
          setBooking(data);
          toast.success(action === 'checkin' ? 'Đã check-in' : 'Đã huỷ đặt bàn');
        },
        onError: (err) => toast.error(err instanceof Error ? err.message : 'Thao tác thất bại'),
      },
    );
  }

  return (
    <div>
      <PageHeader
        title="Đặt bàn"
        description="Tìm bàn trống theo thời gian/số khách, đặt bàn và theo dõi trạng thái realtime."
      />

      <div className="grid gap-6 lg:grid-cols-[1fr_1.4fr]">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <CalendarClock className="h-4 w-4 text-brand-500" /> Thông tin đặt bàn
            </CardTitle>
          </CardHeader>
          <CardContent>
            <form onSubmit={doSearch} className="space-y-3">
              <div>
                <Label htmlFor="start">Bắt đầu</Label>
                <Input
                  id="start"
                  type="datetime-local"
                  value={start}
                  onChange={(e) => setStart(e.target.value)}
                />
              </div>
              <div>
                <Label htmlFor="end">Kết thúc</Label>
                <Input id="end" type="datetime-local" value={end} onChange={(e) => setEnd(e.target.value)} />
              </div>
              <div>
                <Label htmlFor="party">Số khách</Label>
                <Input
                  id="party"
                  type="number"
                  min={1}
                  max={50}
                  value={partySize}
                  onChange={(e) => setPartySize(Number(e.target.value))}
                />
              </div>
              <Button type="submit" className="w-full" loading={available.isFetching}>
                Tìm bàn trống
              </Button>
            </form>
          </CardContent>
        </Card>

        <div className="space-y-6">
          {search && (
            <Card>
              <CardHeader>
                <CardTitle>Bàn trống ({available.data?.length ?? 0})</CardTitle>
              </CardHeader>
              <CardContent>
                {available.isLoading ? (
                  <Spinner />
                ) : (available.data ?? []).length === 0 ? (
                  <p className="text-sm text-slate-500">Không có bàn phù hợp, thử khung giờ khác.</p>
                ) : (
                  <div className="grid gap-2 sm:grid-cols-3">
                    {available.data!.map((t) => (
                      <button
                        key={t.id}
                        onClick={() => setSelected(t)}
                        className={`rounded-lg border p-3 text-left transition ${
                          selected?.id === t.id
                            ? 'border-brand-500 bg-brand-50'
                            : 'border-slate-200 hover:border-brand-300'
                        }`}
                      >
                        <p className="font-semibold text-slate-800">Bàn {t.number}</p>
                        <p className="text-xs text-slate-500">{t.capacity} chỗ</p>
                      </button>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>
          )}

          {selected && !booking && (
            <Card>
              <CardHeader>
                <CardTitle>Xác nhận đặt bàn {selected.number}</CardTitle>
              </CardHeader>
              <CardContent className="space-y-3">
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <Label htmlFor="name">Tên khách</Label>
                    <Input id="name" value={customerName} onChange={(e) => setCustomerName(e.target.value)} />
                  </div>
                  <div>
                    <Label htmlFor="phone">Số điện thoại</Label>
                    <Input
                      id="phone"
                      value={customerPhone}
                      onChange={(e) => setCustomerPhone(e.target.value)}
                    />
                  </div>
                </div>
                <div>
                  <Label htmlFor="note">Ghi chú</Label>
                  <Textarea id="note" rows={2} value={note} onChange={(e) => setNote(e.target.value)} />
                </div>
                <Button
                  className="w-full"
                  loading={createBooking.isPending}
                  disabled={!customerName.trim() || !customerPhone.trim()}
                  onClick={submitBooking}
                >
                  Xác nhận đặt bàn
                </Button>
              </CardContent>
            </Card>
          )}

          {booking && (
            <BookingPanel
              booking={booking}
              onCheckin={() => act(booking.id, 'checkin')}
              onCancel={() => act(booking.id, 'cancel')}
              busy={bookingAction.isPending}
            />
          )}
        </div>
      </div>
    </div>
  );
}

function BookingPanel({
  booking,
  onCheckin,
  onCancel,
  busy,
}: {
  booking: Booking;
  onCheckin: () => void;
  onCancel: () => void;
  busy: boolean;
}) {
  const [events, setEvents] = useState<StatusUpdate[]>([]);

  useEffect(() => {
    const controller = new AbortController();
    void openSse(apiUrl(`/api/bookings/${booking.id}/status`), {
      signal: controller.signal,
      onEvent: (event, data) => {
        if (event === 'status') {
          try {
            setEvents((prev) => [JSON.parse(data) as StatusUpdate, ...prev].slice(0, 8));
          } catch {
            /* ignore */
          }
        }
      },
    });
    return () => controller.abort();
  }, [booking.id]);

  return (
    <Card>
      <CardHeader className="flex-row items-center justify-between">
        <CardTitle className="flex items-center gap-2">
          <CheckCircle2 className="h-4 w-4 text-emerald-500" /> Đặt bàn của bạn
        </CardTitle>
        <Badge className={BOOKING_STATUS_COLOR[booking.status]}>
          {BOOKING_STATUS_LABEL[booking.status]}
        </Badge>
      </CardHeader>
      <CardContent className="space-y-3 text-sm">
        <div className="grid grid-cols-2 gap-2 text-slate-600">
          <p>
            <span className="text-slate-400">Mã:</span> {booking.id.slice(0, 8)}…
          </p>
          <p>
            <span className="text-slate-400">Bàn:</span> #{booking.tableId}
          </p>
          <p>
            <span className="text-slate-400">Khách:</span> {booking.customerName}
          </p>
          <p>
            <span className="text-slate-400">SĐT:</span> {booking.customerPhone}
          </p>
          <p className="col-span-2">
            <span className="text-slate-400">Thời gian:</span> {formatDateTime(booking.startTime)} →{' '}
            {formatDateTime(booking.endTime)}
          </p>
        </div>
        <div className="flex gap-2">
          {(booking.status === 'PENDING' || booking.status === 'CONFIRMED') && (
            <Button size="sm" loading={busy} onClick={onCheckin}>
              Check-in
            </Button>
          )}
          {(booking.status === 'PENDING' || booking.status === 'CONFIRMED') && (
            <Button size="sm" variant="outline" loading={busy} onClick={onCancel}>
              Huỷ
            </Button>
          )}
        </div>

        <div className="rounded-lg bg-slate-50 p-3">
          <p className="mb-2 text-xs font-medium uppercase tracking-wide text-slate-400">
            Trạng thái realtime (SSE)
          </p>
          {events.length === 0 ? (
            <p className="text-xs text-slate-400">Đang lắng nghe thay đổi…</p>
          ) : (
            <ul className="space-y-1 text-xs text-slate-600">
              {events.map((e, i) => (
                <li key={i} className="flex items-center gap-2">
                  {e.bookingStatus && (
                    <Badge className={BOOKING_STATUS_COLOR[e.bookingStatus]}>
                      {BOOKING_STATUS_LABEL[e.bookingStatus]}
                    </Badge>
                  )}
                  {e.orderStatus && <span>đơn: {e.orderStatus}</span>}
                  <span className="text-slate-400">{e.message}</span>
                </li>
              ))}
            </ul>
          )}
        </div>
        {booking.note && <p className="text-xs text-slate-400">Ghi chú: {booking.note}</p>}
      </CardContent>
    </Card>
  );
}

export default function BookingPage() {
  return (
    <RequireAuth>
      <BookingContent />
    </RequireAuth>
  );
}
