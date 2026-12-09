export type OrderStatus = 'PENDING' | 'CONFIRMED' | 'SHIPPING' | 'COMPLETED' | 'REJECTED' | 'CANCELLED';

export type DeliveryMethod = 'MEET' | 'SELLER_DELIVERS';

export interface PurchaseRequest {
  source: 'CART' | 'BUY_NOW';
  productIds: number[];
  receiverName: string;
  receiverPhone: string;
  receiverAddress: string;
  deliveryMethod: DeliveryMethod;
  note?: string;
}

export interface OrderItem {
  productId: number;
  productName: string;
  unitPrice: number;
}

export interface PurchasePart {
  id: number;
  orderCode: string;
  sellerId: number;
  sellerName: string;
  status: OrderStatus;
  totalAmount: number;
  items: OrderItem[];
}

export interface PurchaseResponse {
  id: number;
  purchaseCode: string;
  totalAmount: number;
  createdAt: string;
  parts: PurchasePart[];
}

export interface PurchaseSummary {
  id: number;
  purchaseCode: string;
  createdAt: string;
  totalAmount: number;
  partCount: number;
  partStatuses: OrderStatus[];
}

export interface SellerPartSummary {
  id: number;
  orderCode: string;
  buyerName: string;
  status: OrderStatus;
  createdAt: string;
  totalAmount: number;
  items: OrderItem[];
}

export interface OrderPartDetail {
  id: number;
  orderCode: string;
  purchaseId: number;
  sellerId: number;
  sellerName: string;
  buyerId: number;
  buyerName: string;
  status: OrderStatus;
  totalAmount: number;
  createdAt: string;
  items: OrderItem[];
}

export interface OrderStatusHistory {
  fromStatus: OrderStatus | null;
  toStatus: OrderStatus;
  changedBy: number | null;
  reason: string | null;
  createdAt: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export const orderStatusLabels: Record<OrderStatus, string> = {
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  SHIPPING: 'Đang giao nhận',
  COMPLETED: 'Hoàn thành',
  REJECTED: 'Đã từ chối',
  CANCELLED: 'Đã hủy',
};
