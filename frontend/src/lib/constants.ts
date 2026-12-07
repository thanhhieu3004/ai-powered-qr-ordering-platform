import type {
  BookingStatus,
  KitchenOrderStatus,
  OrderStatus,
  PaymentStatus,
  Sentiment,
  TableStatus,
} from '@/types/domain';

export const BOOKING_STATUS_LABEL: Record<BookingStatus, string> = {
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  CHECKED_IN: 'Đã check-in',
  CANCELLED: 'Đã huỷ',
  COMPLETED: 'Hoàn tất',
  NO_SHOW: 'Không đến',
};

export const BOOKING_STATUS_COLOR: Record<BookingStatus, string> = {
  PENDING: 'bg-amber-100 text-amber-700',
  CONFIRMED: 'bg-blue-100 text-blue-700',
  CHECKED_IN: 'bg-emerald-100 text-emerald-700',
  CANCELLED: 'bg-rose-100 text-rose-700',
  COMPLETED: 'bg-slate-200 text-slate-700',
  NO_SHOW: 'bg-rose-100 text-rose-700',
};

export const ORDER_STATUS_LABEL: Record<OrderStatus, string> = {
  DRAFT: 'Nháp',
  CONFIRMED: 'Đã xác nhận',
  PREPARING: 'Đang chế biến',
  READY: 'Sẵn sàng',
  SERVED: 'Đã phục vụ',
  PAID: 'Đã thanh toán',
  CANCELLED: 'Đã huỷ',
};

export const ORDER_STATUS_COLOR: Record<OrderStatus, string> = {
  DRAFT: 'bg-slate-100 text-slate-700',
  CONFIRMED: 'bg-blue-100 text-blue-700',
  PREPARING: 'bg-amber-100 text-amber-700',
  READY: 'bg-emerald-100 text-emerald-700',
  SERVED: 'bg-teal-100 text-teal-700',
  PAID: 'bg-violet-100 text-violet-700',
  CANCELLED: 'bg-rose-100 text-rose-700',
};

export const TABLE_STATUS_LABEL: Record<TableStatus, string> = {
  EMPTY: 'Trống',
  RESERVED: 'Đã đặt',
  OCCUPIED: 'Có khách',
  ORDERING: 'Đang gọi món',
  PAID: 'Đã thanh toán',
  CANCELLED: 'Đã huỷ',
};

export const TABLE_STATUS_COLOR: Record<TableStatus, string> = {
  EMPTY: 'bg-emerald-100 text-emerald-700',
  RESERVED: 'bg-blue-100 text-blue-700',
  OCCUPIED: 'bg-amber-100 text-amber-700',
  ORDERING: 'bg-orange-100 text-orange-700',
  PAID: 'bg-violet-100 text-violet-700',
  CANCELLED: 'bg-rose-100 text-rose-700',
};

export const KDS_STATUS_LABEL: Record<KitchenOrderStatus, string> = {
  NEW: 'Mới',
  PREPARING: 'Đang làm',
  READY: 'Sẵn sàng',
  SERVED: 'Đã phục vụ',
  CANCELLED: 'Đã huỷ',
};

export const KDS_STATUS_COLOR: Record<KitchenOrderStatus, string> = {
  NEW: 'bg-amber-100 text-amber-700',
  PREPARING: 'bg-blue-100 text-blue-700',
  READY: 'bg-emerald-100 text-emerald-700',
  SERVED: 'bg-slate-200 text-slate-700',
  CANCELLED: 'bg-rose-100 text-rose-700',
};

export const PAYMENT_STATUS_LABEL: Record<PaymentStatus, string> = {
  PENDING: 'Chờ thanh toán',
  SUCCESS: 'Thành công',
  FAILED: 'Thất bại',
  REFUNDED: 'Đã hoàn tiền',
};

export const SENTIMENT_LABEL: Record<Sentiment, string> = {
  POSITIVE: 'Tích cực',
  NEGATIVE: 'Tiêu cực',
  NEUTRAL: 'Trung lập',
};

/** Bàn trống để bắt đầu/gọi món */
export const ORDERABLE_TABLE_STATUS: TableStatus[] = ['OCCUPIED', 'ORDERING'];

export const KDS_BOARD_STATUSES: KitchenOrderStatus[] = ['NEW', 'PREPARING', 'READY'];
