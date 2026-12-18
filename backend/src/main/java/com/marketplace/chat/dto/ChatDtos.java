package com.marketplace.chat.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Các kiểu dữ liệu trả về / nhận vào của UC15 (chat người mua – người bán). */
public final class ChatDtos {

    private ChatDtos() {
    }

    public record ChatUser(Long id, String fullName) {
    }

    public record ConversationItem(
            Long id,
            ChatUser otherUser,
            String lastMessage,
            LocalDateTime lastMessageAt,
            long unreadCount
    ) {
    }

    public record MessageItem(
            Long id,
            Long senderId,
            String content,
            Long productId,
            String productName,
            boolean mine,
            LocalDateTime createdAt
    ) {
    }

    public record MessageList(ChatUser otherUser, List<MessageItem> items) {
    }

    public record StartConversationRequest(Long userId) {
    }

    public record SendMessageRequest(String content, Long productId) {
    }

    public record ConversationId(Long id) {
    }
}
