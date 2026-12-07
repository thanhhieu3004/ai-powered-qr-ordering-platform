// ===== Enums (serialize dạng UPPERCASE) =====
export type BookingStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'CHECKED_IN'
  | 'CANCELLED'
  | 'COMPLETED'
  | 'NO_SHOW';

export type OrderStatus =
  | 'DRAFT'
  | 'CONFIRMED'
  | 'PREPARING'
  | 'READY'
  | 'SERVED'
  | 'PAID'
  | 'CANCELLED';

export type OrderItemStatus = 'PENDING' | 'PREPARING' | 'READY' | 'SERVED';

export type TableStatus =
  | 'EMPTY'
  | 'RESERVED'
  | 'OCCUPIED'
  | 'ORDERING'
  | 'PAID'
  | 'CANCELLED';

export type PaymentMethod = 'VNPAY' | 'MOMO';
export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED';
export type KitchenOrderStatus = 'NEW' | 'PREPARING' | 'READY' | 'SERVED' | 'CANCELLED';
export type Sentiment = 'POSITIVE' | 'NEGATIVE' | 'NEUTRAL';

// ===== booking-order-service =====
export interface AvailableTable {
  id: number;
  number: string;
  capacity: number;
  status: TableStatus;
}

export interface TableResponse {
  id: number;
  restaurantId: number;
  floorId: number | null;
  number: string;
  capacity: number;
  status: TableStatus;
}

export interface CreateBookingRequest {
  tableId: number;
  customerPhone: string;
  customerName: string;
  partySize: number;
  startTime: string; // ISO-8601 Instant
  endTime: string; // ISO-8601 Instant
  note?: string | null;
}

export interface Booking {
  id: string;
  tableId: number;
  customerPhone: string;
  customerName: string;
  partySize: number;
  startTime: string;
  endTime: string;
  status: BookingStatus;
  note: string | null;
  createdAt: string;
}

export interface CreateOrderRequest {
  bookingId?: string | null;
  tableId: number;
}

export interface AddOrderItemRequest {
  dishId: string;
  quantity: number;
  note?: string | null;
}

export interface OrderItem {
  dishId: string;
  dishName: string;
  quantity: number;
  unitPrice: number;
  status: OrderItemStatus;
  note: string | null;
}

export interface Order {
  id: string;
  bookingId: string | null;
  tableId: number;
  status: OrderStatus;
  totalAmount: number;
  items: OrderItem[];
  createdAt: string;
  updatedAt: string;
}

export interface StatusUpdate {
  type: 'TABLE' | 'ORDER' | 'BOOKING';
  bookingId: string;
  tableId: number | null;
  tableStatus: TableStatus | null;
  orderId: string | null;
  orderStatus: OrderStatus | null;
  bookingStatus: BookingStatus | null;
  message: string;
  timestamp: string;
}

// ===== menu-review-service =====
export interface Category {
  id: number;
  name: string;
  description: string | null;
  displayOrder: number;
}

export interface CategoryRequest {
  name: string;
  description?: string | null;
  displayOrder: number;
}

export interface Dish {
  id: string;
  name: string;
  description: string | null;
  price: number;
  categoryId: number | null;
  imageUrl: string | null;
  active: boolean;
  allergens: string[];
  stock: number;
  promoStock: number;
}

export interface DishRequest {
  name: string;
  description?: string | null;
  price: number;
  categoryId?: number | null;
  imageUrl?: string | null;
  allergens?: string[] | null;
  stock: number;
  promoStock: number;
}

export interface SyncEmbeddingResponse {
  processed: number;
  embeddingEnabled: boolean;
}

export interface ComboItem {
  dishId: string;
  quantity: number;
}

export interface Combo {
  id: number;
  name: string;
  description: string | null;
  discountPercent: number;
  active: boolean;
  items: ComboItem[];
}

export interface ComboRequest {
  name: string;
  description?: string | null;
  discountPercent: number;
  items?: ComboItem[] | null;
}

export interface Review {
  id: number;
  dishId: string;
  customerPhone: string;
  rating: number;
  comment: string | null;
  sentiment: Sentiment | null;
  createdAt: string;
}

export interface ReviewRequest {
  customerPhone: string;
  rating: number;
  comment?: string | null;
}

// ===== payment-kitchen-service =====
export interface PayRequest {
  method: PaymentMethod;
  amount: number;
  bookingId?: string | null;
  orderId?: string | null;
  orderInfo?: string | null;
}

export interface PayResponse {
  transactionId: string;
  method: PaymentMethod;
  status: PaymentStatus;
  amount: number;
  payUrl: string | null;
  gatewayRef: string | null;
  reused: boolean;
}

export interface TransactionResponse {
  transactionId: string;
  method: PaymentMethod;
  status: PaymentStatus;
  amount: number;
  gatewayRef: string | null;
  payUrl: string | null;
}

export interface KdsItem {
  dishName: string;
  quantity: number;
  note: string | null;
  status: KitchenOrderStatus;
}

export interface KdsOrder {
  id: string;
  orderId: string;
  tableId: number | null;
  kitchenId: string;
  status: KitchenOrderStatus;
  items: KdsItem[];
  createdAt: string;
}

export interface KdsStreamEvent {
  type: 'ORDER_NEW' | 'ORDER_STATUS' | string;
  kitchenOrderId: string;
  orderId: string;
  tableId: number | null;
  status: KitchenOrderStatus;
  message: string;
  items: { dishName: string; quantity: number; note: string }[];
}

// ===== ai-assistant-service =====
export interface ChatRequest {
  sessionId?: string | null;
  message: string;
}

export interface SessionResponse {
  sessionId: string;
}

export interface AiStatus {
  demo: boolean;
  toolCalling: boolean;
}

export interface MessageView {
  role: 'USER' | 'ASSISTANT' | 'SYSTEM' | string;
  content: string;
}

export interface McpToolInfo {
  name: string;
  description: string;
}

export interface McpToolResult {
  name: string;
  result: string;
}
