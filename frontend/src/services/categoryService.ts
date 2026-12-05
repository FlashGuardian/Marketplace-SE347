import apiClient from './apiClient';

export interface Category {
  id: number;
  name: string;
  description: string | null;
  isActive: boolean;
  productCount: number;
}

export interface CategoryInput {
  name: string;
  description?: string;
}

export interface ApiErrorBody {
  code?: string;
  message?: string;
  fields?: Record<string, string>;
}

// UC19: /api/admin/categories (chỉ Admin).
export const categoryService = {
  list: async (): Promise<Category[]> => (await apiClient.get<Category[]>('/admin/categories')).data,
  create: async (input: CategoryInput): Promise<number> =>
    (await apiClient.post<{ id: number }>('/admin/categories', input)).data.id,
  update: async (id: number, input: CategoryInput): Promise<void> => {
    await apiClient.patch(`/admin/categories/${id}`, input);
  },
  setActive: async (id: number, isActive: boolean): Promise<void> => {
    await apiClient.patch(`/admin/categories/${id}/active`, { isActive });
  },
  remove: async (id: number): Promise<void> => {
    await apiClient.delete(`/admin/categories/${id}`);
  },
};

// Lấy mã lỗi và thông báo tiếng Việt từ lỗi của apiClient: {status, message, data}, trong đó data là
// phản hồi {code, message, fields?} của backend. Vẫn đọc được dạng lỗi axios gốc (error.response).
export function readApiError(error: unknown): { status?: number; code?: string; message: string } {
  const e = error as {
    status?: number;
    message?: string;
    data?: ApiErrorBody;
    response?: { status?: number; data?: ApiErrorBody };
  };
  const status = e?.status ?? e?.response?.status;
  const data = e?.data ?? e?.response?.data;
  if (status === undefined && !data) return { message: 'Không kết nối được máy chủ. Vui lòng thử lại.' };
  if (status === 401) return { status: 401, message: 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.' };
  if (status === 403) return { status: 403, message: 'Bạn không có quyền thực hiện thao tác này.' };
  return { status, code: data?.code, message: data?.message ?? e?.message ?? 'Có lỗi xảy ra, vui lòng thử lại.' };
}
