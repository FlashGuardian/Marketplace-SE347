import apiClient from './apiClient';
import type { ReportReason } from './reportService';

export type ReportStatus = 'PENDING' | 'RESOLVED';
export type ReportTargetType = 'PRODUCT' | 'USER';
export type ReportResult = 'VALID' | 'REJECTED';
export type ReportAction = 'NONE' | 'REMOVE_PRODUCT' | 'LOCK_ACCOUNT';

export interface AdminReport {
  id: number;
  targetType: ReportTargetType;
  reason: ReportReason;
  description: string;
  status: ReportStatus;
  createdAt: string;
  reporterId: number;
  reporterName: string | null;
  productId: number | null;
  productName: string | null;
  reportedUserId: number | null;
  reportedUserName: string | null;
  result: ReportResult | null;
  actionTaken: ReportAction | null;
  handlerNote: string | null;
  handledAt: string | null;
}

export interface AdminReportPage {
  items: AdminReport[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface AdminReportQuery {
  status?: ReportStatus;
  targetType?: ReportTargetType;
  page?: number;
  size?: number;
}

export interface HandleReportInput {
  result: ReportResult;
  actionTaken?: ReportAction;
  handlerNote: string;
}

// UC21: Admin xem danh sách báo cáo và ghi kết quả xử lý. REMOVE_PRODUCT do UC20 (Kiểm duyệt sản phẩm) đảm nhiệm.
export const adminReportService = {
  list: async (params: AdminReportQuery): Promise<AdminReportPage> =>
    (await apiClient.get<AdminReportPage>('/admin/reports', { params })).data,
  handle: async (id: number, input: HandleReportInput): Promise<AdminReport> =>
    (await apiClient.patch<AdminReport>(`/admin/reports/${id}/handle`, input)).data,
};
