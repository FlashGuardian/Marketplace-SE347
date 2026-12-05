import apiClient from './apiClient';

export type ReportReason = 'PROHIBITED_ITEM' | 'MISDESCRIBED' | 'SCAM' | 'SPAM' | 'OTHER';

export const reportReasonLabels: Record<ReportReason, string> = {
  PROHIBITED_ITEM: 'Hàng cấm hoặc vi phạm pháp luật',
  MISDESCRIBED: 'Sản phẩm sai mô tả',
  SCAM: 'Nghi ngờ lừa đảo',
  SPAM: 'Spam hoặc quảng cáo',
  OTHER: 'Lý do khác',
};

export interface ReportInput {
  targetType: 'PRODUCT' | 'USER';
  productId?: number;
  reportedUserId?: number;
  reason: ReportReason;
  description?: string;
}

// UC17.1: gửi báo cáo vi phạm (cần đăng nhập). Lỗi nghiệp vụ trả {code, message}: SELF_REPORT,
// DUPLICATE_PENDING_REPORT, PRODUCT_NOT_FOUND, USER_NOT_FOUND, VALIDATION_ERROR.
export const reportService = {
  create: async (input: ReportInput): Promise<{ id: number; status: string }> =>
    (await apiClient.post<{ id: number; status: string }>('/reports', input)).data,
};

// Thông báo lỗi tiếng Việt từ backend; apiClient trả {status, message, data}.
export function reportErrorMessage(error: unknown, fallback: string): string {
  const e = error as { message?: string; data?: { message?: string }; response?: { data?: { message?: string } } };
  return e?.data?.message ?? e?.response?.data?.message ?? e?.message ?? fallback;
}
