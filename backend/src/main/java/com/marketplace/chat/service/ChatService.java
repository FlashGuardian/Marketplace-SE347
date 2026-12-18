package com.marketplace.chat.service;

import com.marketplace.chat.dto.ChatDtos.ChatUser;
import com.marketplace.chat.dto.ChatDtos.ConversationId;
import com.marketplace.chat.dto.ChatDtos.ConversationItem;
import com.marketplace.chat.dto.ChatDtos.MessageItem;
import com.marketplace.chat.dto.ChatDtos.MessageList;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * UC15 Chat người mua – người bán. Mỗi cặp người dùng có đúng một cuộc trò chuyện (user1_id nhỏ hơn user2_id).
 * Chỉ hai người trong cuộc trò chuyện mới đọc và gửi được tin nhắn. Giao diện lấy tin mới bằng polling.
 */
@Service
public class ChatService {

    static final int MAX_CONTENT_LENGTH = 1000;
    static final int MAX_MESSAGES = 200;

    private final JdbcClient jdbc;

    public ChatService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<ConversationItem> list(String email) {
        long me = userId(email);
        return jdbc.sql("""
                        SELECT c.id, c.last_message_at, o.id AS other_id, o.full_name AS other_name,
                               (SELECT m.content FROM messages m WHERE m.conversation_id = c.id
                                 ORDER BY m.id DESC LIMIT 1) AS last_content,
                               (SELECT COUNT(*) FROM messages m WHERE m.conversation_id = c.id
                                   AND m.sender_id <> :me AND m.is_read = FALSE) AS unread
                          FROM conversations c
                          JOIN users o ON o.id = CASE WHEN c.user1_id = :me THEN c.user2_id ELSE c.user1_id END
                         WHERE c.user1_id = :me OR c.user2_id = :me
                         ORDER BY COALESCE(c.last_message_at, c.created_at) DESC, c.id DESC
                        """)
                .param("me", me)
                .query((rs, row) -> new ConversationItem(
                        rs.getLong("id"),
                        new ChatUser(rs.getLong("other_id"), rs.getString("other_name")),
                        rs.getString("last_content"),
                        rs.getTimestamp("last_message_at") == null
                                ? null : rs.getTimestamp("last_message_at").toLocalDateTime(),
                        rs.getLong("unread")))
                .list();
    }

    /** Mở cuộc trò chuyện với một người dùng khác; chưa có thì tạo mới. */
    @Transactional
    public ConversationId start(String email, Long otherId) {
        long me = userId(email);
        if (otherId == null || otherId <= 0) {
            throw new ChatException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Thiếu người nhận tin nhắn.");
        }
        if (otherId == me) {
            throw new ChatException(HttpStatus.BAD_REQUEST, "CHAT_SELF", "Bạn không thể nhắn tin cho chính mình.");
        }
        Long active = jdbc.sql("SELECT COUNT(*) FROM users WHERE id = :id AND status = 'ACTIVE'")
                .param("id", otherId).query(Long.class).single();
        if (active == null || active == 0) {
            throw new ChatException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng để nhắn tin.");
        }
        long low = Math.min(me, otherId);
        long high = Math.max(me, otherId);
        List<Long> existing = jdbc.sql("SELECT id FROM conversations WHERE user1_id = :a AND user2_id = :b")
                .param("a", low).param("b", high).query(Long.class).list();
        if (!existing.isEmpty()) {
            return new ConversationId(existing.get(0));
        }
        jdbc.sql("INSERT INTO conversations (user1_id, user2_id) VALUES (:a, :b)")
                .param("a", low).param("b", high).update();
        Long id = jdbc.sql("SELECT id FROM conversations WHERE user1_id = :a AND user2_id = :b")
                .param("a", low).param("b", high).query(Long.class).single();
        return new ConversationId(id);
    }

    /** Đọc tin nhắn (cũ đến mới) và đánh dấu tin của người kia là đã đọc. */
    @Transactional
    public MessageList messages(String email, Long conversationId) {
        long me = userId(email);
        ChatUser other = otherParty(conversationId, me);
        jdbc.sql("UPDATE messages SET is_read = TRUE WHERE conversation_id = :c AND sender_id <> :me AND is_read = FALSE")
                .param("c", conversationId).param("me", me).update();
        List<MessageItem> items = jdbc.sql("""
                        SELECT * FROM (
                          SELECT m.id, m.sender_id, m.content, m.product_id, p.name AS product_name, m.created_at
                            FROM messages m
                            LEFT JOIN products p ON p.id = m.product_id
                           WHERE m.conversation_id = :c
                           ORDER BY m.id DESC
                           LIMIT :limit
                        ) t ORDER BY t.id ASC
                        """)
                .param("c", conversationId).param("limit", MAX_MESSAGES)
                .query((rs, row) -> new MessageItem(
                        rs.getLong("id"),
                        rs.getLong("sender_id"),
                        rs.getString("content"),
                        rs.getObject("product_id") == null ? null : rs.getLong("product_id"),
                        rs.getString("product_name"),
                        rs.getLong("sender_id") == me,
                        rs.getTimestamp("created_at").toLocalDateTime()))
                .list();
        return new MessageList(other, items);
    }

    @Transactional
    public MessageItem send(String email, Long conversationId, String content, Long productId) {
        long me = userId(email);
        otherParty(conversationId, me);
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new ChatException(HttpStatus.BAD_REQUEST, "EMPTY_MESSAGE", "Nội dung tin nhắn không được để trống.");
        }
        if (text.length() > MAX_CONTENT_LENGTH) {
            throw new ChatException(HttpStatus.BAD_REQUEST, "MESSAGE_TOO_LONG",
                    "Tin nhắn tối đa " + MAX_CONTENT_LENGTH + " ký tự.");
        }
        Long product = null;
        if (productId != null) {
            Long exists = jdbc.sql("SELECT COUNT(*) FROM products WHERE id = :id")
                    .param("id", productId).query(Long.class).single();
            product = exists != null && exists > 0 ? productId : null;
        }
        jdbc.sql("INSERT INTO messages (conversation_id, sender_id, content, product_id) VALUES (:c, :s, :t, :p)")
                .param("c", conversationId).param("s", me).param("t", text).param("p", product).update();
        LocalDateTime now = LocalDateTime.now();
        jdbc.sql("UPDATE conversations SET last_message_at = :now WHERE id = :c")
                .param("now", now).param("c", conversationId).update();
        return new MessageItem(null, me, text, product, null, true, now);
    }

    private ChatUser otherParty(Long conversationId, long me) {
        List<ChatUser> found = jdbc.sql("""
                        SELECT o.id, o.full_name
                          FROM conversations c
                          JOIN users o ON o.id = CASE WHEN c.user1_id = :me THEN c.user2_id ELSE c.user1_id END
                         WHERE c.id = :c AND (c.user1_id = :me OR c.user2_id = :me)
                        """)
                .param("c", conversationId).param("me", me)
                .query((rs, row) -> new ChatUser(rs.getLong("id"), rs.getString("full_name")))
                .list();
        if (found.isEmpty()) {
            throw new ChatException(HttpStatus.NOT_FOUND, "CONVERSATION_NOT_FOUND", "Không tìm thấy cuộc trò chuyện.");
        }
        return found.get(0);
    }

    private long userId(String email) {
        List<Long> ids = jdbc.sql("SELECT id FROM users WHERE email = :email")
                .param("email", email).query(Long.class).list();
        if (ids.isEmpty()) {
            throw new ChatException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Vui lòng đăng nhập.");
        }
        return ids.get(0);
    }
}
