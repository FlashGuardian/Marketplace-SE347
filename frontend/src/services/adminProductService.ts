import apiClient from './apiClient';

export type AdminProductStatus = 'SELLING' | 'HELD' | 'SOLD' | 'HIDDEN' | 'REMOVED';
export interface AdminProduct {
  id: number; name: string; price: number; status: AdminProductStatus;
  sellerId: number; sellerName: string; categoryName: string;
  thumbnailUrl: string | null; createdAt: string; violationReason: string | null;
}
export const adminProductService = {
  list: async (status?: AdminProductStatus | 'ALL', keyword?: string): Promise<AdminProduct[]> =>
    (await apiClient.get<AdminProduct[]>('/admin/products', { params: { ...(status && status !== 'ALL' ? { status } : {}), ...(keyword?.trim() ? { keyword: keyword.trim() } : {}) } })).data,
  hide: async (id: number, reason: string): Promise<void> => { await apiClient.post(`/admin/products/${id}/hide`, { reason }); },
  remove: async (id: number, reason: string): Promise<void> => { await apiClient.post(`/admin/products/${id}/remove`, { reason }); },
};
