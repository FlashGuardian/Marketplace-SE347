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
