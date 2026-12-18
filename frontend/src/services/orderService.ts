import apiClient from './apiClient';

import type {
  OrderPartDetail,
  OrderStatusHistory,
  PageResponse,
  PurchaseRequest,
  PurchaseResponse,
  PurchaseSummary,
  SellerPartSummary,
} from '../types/order';

export const orderService = {
  async createPurchase(body: PurchaseRequest, idempotencyKey: string): Promise<PurchaseResponse> {
    const response = await apiClient.post<PurchaseResponse>('/orders/purchases', body, {
      headers: { 'Idempotency-Key': idempotencyKey },
    });
    return response.data;
  },

  async listPurchases(page: number, size = 10): Promise<PageResponse<PurchaseSummary>> {
    const response = await apiClient.get<PageResponse<PurchaseSummary>>('/orders/purchases', {
      params: { page, size },
    });
    return response.data;
  },

  async getPurchase(purchaseId: number): Promise<PurchaseResponse> {
    const response = await apiClient.get<PurchaseResponse>(`/orders/purchases/${purchaseId}`);
    return response.data;
  },

  async listSellerParts(page: number, size = 10): Promise<PageResponse<SellerPartSummary>> {
    const response = await apiClient.get<PageResponse<SellerPartSummary>>('/orders/seller-parts', {
      params: { page, size },
    });
    return response.data;
  },

  async getPart(partId: number): Promise<OrderPartDetail> {
    const response = await apiClient.get<OrderPartDetail>(`/orders/parts/${partId}`);
    return response.data;
  },

  async getPartHistory(partId: number): Promise<OrderStatusHistory[]> {
    const response = await apiClient.get<OrderStatusHistory[]>(`/orders/parts/${partId}/history`);
    return response.data;
  },
};
=======

export type OrderParty = 'BUYER' | 'SELLER';
export type OrderStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'SHIPPING'
  | 'COMPLETED'
  | 'REJECTED'
  | 'CANCELLED';

export interface OrderItem {
  productId: number;
  productName: string;
  unitPrice: number;
}

export interface MyOrder {
  orderId: number;
  orderCode: string;
  status: OrderStatus;
  statusLabel: string;
  totalAmount: number;
  expiresAt: string;
  completedAt: string | null;
  rejectReason: string | null;
  cancelReason: string | null;
  items: OrderItem[];
}

export const orderService = {
  list: async (party: OrderParty): Promise<MyOrder[]> =>
    (await apiClient.get<MyOrder[]>('/orders/mine', { params: { party } })).data,
  accept: async (orderId: number): Promise<void> => {
    await apiClient.post(`/orders/${orderId}/accept`);
  },
  reject: async (orderId: number, reason: string): Promise<void> => {
    await apiClient.post(`/orders/${orderId}/reject`, { reason });
  },
  cancel: async (orderId: number, reason: string): Promise<void> => {
    await apiClient.post(`/orders/${orderId}/cancel`, { reason });
  },
  ship: async (orderId: number): Promise<void> => {
    await apiClient.post(`/orders/${orderId}/ship`);
  },
  markReceived: async (orderId: number): Promise<void> => {
    await apiClient.post(`/orders/${orderId}/received`);
  },
};

export function readOrderError(error: unknown): string {
  const value = error as {
    message?: string;
    data?: { message?: string; error?: string };
    response?: { data?: { message?: string; error?: string } };
  };
  const data = value?.data ?? value?.response?.data;
  return data?.message
    ?? data?.error
    ?? value?.message
    ?? 'Có lỗi xảy ra, vui lòng thử lại.';
}

