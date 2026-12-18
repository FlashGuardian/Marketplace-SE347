import apiClient from './apiClient';

export interface ChatUser {
  id: number;
  fullName: string;
}

export interface ConversationItem {
  id: number;
  otherUser: ChatUser;
  lastMessage: string | null;
  lastMessageAt: string | null;
  unreadCount: number;
}

export interface ChatMessage {
  id: number | null;
  senderId: number;
  content: string;
  productId: number | null;
  productName: string | null;
  mine: boolean;
  createdAt: string;
}

export interface MessageList {
  otherUser: ChatUser;
  items: ChatMessage[];
}

// UC15: chat người mua – người bán. Tin mới lấy bằng polling.
export const chatService = {
  conversations: async (): Promise<ConversationItem[]> => (await apiClient.get<ConversationItem[]>('/chat/conversations')).data,
  start: async (userId: number): Promise<number> =>
    (await apiClient.post<{ id: number }>('/chat/conversations', { userId })).data.id,
  messages: async (conversationId: number): Promise<MessageList> =>
    (await apiClient.get<MessageList>(`/chat/conversations/${conversationId}/messages`)).data,
  send: async (conversationId: number, content: string, productId?: number): Promise<void> => {
    await apiClient.post(`/chat/conversations/${conversationId}/messages`, { content, productId: productId ?? null });
  },
};

export function readChatError(error: unknown): string {
  const e = error as { status?: number; message?: string; data?: { message?: string }; response?: { status?: number; data?: { message?: string } } };
  const status = e?.status ?? e?.response?.status;
  if (status === 401) return 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.';
  return e?.data?.message ?? e?.response?.data?.message ?? e?.message ?? 'Có lỗi xảy ra, vui lòng thử lại.';
}
