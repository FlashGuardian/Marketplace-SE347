import apiClient from './apiClient';

export type AuditTargetType = 'USER' | 'CATEGORY' | 'PRODUCT' | 'REPORT' | 'ORDER';
export type AuditSortField = 'createdAt' | 'action' | 'adminId' | 'targetType' | 'targetId';
export type AuditSortDirection = 'ASC' | 'DESC';

export interface AuditLogItem {
  id: number;
  adminId: number;
  action: string;
  targetType: AuditTargetType;
  targetId: number;
  reason: string | null;
  createdAt: string;
}

export interface AuditLogPage {
  items: AuditLogItem[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface AuditLogQuery {
  page?: number;
  size?: number;
  query?: string;
  adminId?: number;
  targetType?: AuditTargetType;
  targetId?: number;
  from?: string;
  to?: string;
  sortBy?: AuditSortField;
  sortDirection?: AuditSortDirection;
}

export const auditLogService = {
  list: async (params: AuditLogQuery): Promise<AuditLogPage> =>
    (await apiClient.get<AuditLogPage>('/admin/audit-logs', { params })).data,
};

export function readAuditLogApiError(error: unknown): string {
  const e = error as {
    status?: number;
    message?: string;
    data?: { message?: string };
    response?: { status?: number; data?: { message?: string } };
  };
  const status = e?.status ?? e?.response?.status;
  const message = e?.data?.message ?? e?.response?.data?.message ?? e?.message;
  if (status === 401) return 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.';
  if (status === 403) return 'Bạn không có quyền xem nhật ký quản trị.';
  return message ?? 'Không thể tải nhật ký quản trị. Vui lòng thử lại.';
}
