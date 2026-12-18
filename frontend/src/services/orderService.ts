import apiClient from './apiClient';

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
