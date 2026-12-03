import apiClient from './apiClient';

export interface NotificationItem {
  id: number;
  type: string;
  title: string;
  content: string | null;
  refType: 'ORDER' | 'PRODUCT' | 'CONVERSATION' | 'REPORT' | null;
  refId: number | null;
  isRead: boolean;
  createdAt: string;
}

export interface NotificationPage {
  items: NotificationItem[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

// NT.1 đến NT.4: thông báo của tôi (cần đăng nhập).
export const notificationService = {
  list: async (params: { isRead?: boolean; page?: number; size?: number } = {}): Promise<NotificationPage> =>
    (await apiClient.get<NotificationPage>('/notifications', { params })).data,
  unreadCount: async (): Promise<number> =>
    (await apiClient.get<{ count: number }>('/notifications/unread-count')).data.count,
  markRead: async (id: number): Promise<void> => {
    await apiClient.post(`/notifications/${id}/read`);
  },
  markAllRead: async (): Promise<void> => {
    await apiClient.post('/notifications/read-all');
  },
};

// Nơi mở khi bấm vào một thông báo, theo đối tượng nó trỏ tới.
export function notificationTarget(item: NotificationItem): string | null {
  switch (item.refType) {
    case 'ORDER':
      return '/my-orders';
    case 'PRODUCT':
      return item.refId ? `/products/${item.refId}` : null;
    case 'CONVERSATION':
      return '/chat';
    default:
      return null;
  }
}
