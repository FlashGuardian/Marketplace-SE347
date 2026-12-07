import apiClient from './apiClient';

export interface MyReview {
  rating: number;
  comment: string | null;
  createdAt: string;
}

export interface ReviewItem {
  rating: number;
  comment: string | null;
  reviewer: { id: number; fullName: string };
  createdAt: string;
}

export interface UserReviewsPage {
  items: ReviewItem[];
  ratingAvg: number;
  ratingCount: number;
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

// UC16: đánh giá giao dịch. Gửi và xem đánh giá của mình cần đăng nhập; xem đánh giá của một người thì công khai.
export const reviewService = {
  create: async (orderId: number, input: { rating: number; comment?: string }): Promise<{ id: number }> =>
    (await apiClient.post<{ id: number }>(`/orders/${orderId}/reviews`, input)).data,
  // 404 NOT_REVIEWED nghĩa là chưa đánh giá: trả null thay vì ném lỗi.
  mine: async (orderId: number): Promise<MyReview | null> => {
    try {
      return (await apiClient.get<MyReview>(`/orders/${orderId}/reviews/mine`)).data;
    } catch (error) {
      if ((error as { status?: number })?.status === 404) return null;
      throw error;
    }
  },
  forUser: async (userId: number, params: { page?: number; size?: number } = {}): Promise<UserReviewsPage> =>
    (await apiClient.get<UserReviewsPage>(`/users/${userId}/reviews`, { params })).data,
};

// Thông báo lỗi tiếng Việt từ backend; apiClient trả {status, message, data}.
export function reviewErrorMessage(error: unknown, fallback: string): string {
  const e = error as { message?: string; data?: { message?: string }; response?: { data?: { message?: string } } };
  return e?.data?.message ?? e?.response?.data?.message ?? e?.message ?? fallback;
}
