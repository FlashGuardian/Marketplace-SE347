import apiClient from './apiClient';

export type AccountStatus = 'ACTIVE' | 'LOCKED';
export type AccountRole = 'USER' | 'ADMIN';

export interface AdminAccount {
  id: number;
  fullName: string;
  email: string;
  role: AccountRole;
  status: AccountStatus;
}

export interface AdminAccountPage {
  items: AdminAccount[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface AdminAccountDetails extends AdminAccount {
  phone: string;
  avatarUrl: string | null;
  lockReason: string | null;
  buyingOrderCount: number;
  sellingOrderCount: number;
  productCount: number;
  reportCount: number;
}

export interface AdminAccountQuery {
  query?: string;
  status?: AccountStatus;
  page?: number;
  size?: number;
}

// UC18: quản lý tài khoản (Admin). Khóa cần lý do; backend tự hủy đơn liên quan, ẩn sản phẩm, gửi thông báo và ghi nhật ký.
export const adminAccountService = {
  list: async (params: AdminAccountQuery): Promise<AdminAccountPage> =>
    (await apiClient.get<AdminAccountPage>('/admin/accounts', { params })).data,
  details: async (userId: number): Promise<AdminAccountDetails> =>
    (await apiClient.get<AdminAccountDetails>(`/admin/accounts/${userId}`)).data,
  lock: async (userId: number, lockReason: string): Promise<void> => {
    await apiClient.patch(`/admin/accounts/${userId}/lock`, { lockReason });
  },
  unlock: async (userId: number): Promise<void> => {
    await apiClient.patch(`/admin/accounts/${userId}/unlock`);
  },
};

export function readAccountError(error: unknown): string {
  const e = error as {
    status?: number;
    message?: string;
    data?: { message?: string };
    response?: { status?: number; data?: { message?: string } };
  };
  const status = e?.status ?? e?.response?.status;
  if (status === 401) return 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.';
  if (status === 403) return 'Bạn không có quyền thực hiện thao tác này.';
  return e?.data?.message ?? e?.response?.data?.message ?? e?.message ?? 'Có lỗi xảy ra, vui lòng thử lại.';
}
