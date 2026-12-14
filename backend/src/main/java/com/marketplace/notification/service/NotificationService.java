package com.marketplace.notification.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.notification.dto.NotificationPage;
import com.marketplace.notification.dto.NotificationResponse;
import com.marketplace.notification.model.Notification;
import com.marketplace.notification.model.NotificationRefType;
import com.marketplace.notification.model.NotificationType;
import com.marketplace.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Thông báo trong hệ thống (G-10). Các module khác gửi thông báo bằng {@link #notify}; người dùng đọc qua
 * các API NT.1 đến NT.4. Mỗi người chỉ thấy và thao tác trên thông báo của chính mình.
 */
@Service
public class NotificationService {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;
    static final int MAX_CONTENT_LENGTH = 500;

    private final NotificationRepository notifications;
    private final UserRepository users;

    public NotificationService(NotificationRepository notifications, UserRepository users) {
        this.notifications = notifications;
        this.users = users;
    }

    /**
     * Gửi một thông báo. Chạy trong giao dịch của nơi gọi (REQUIRED) nên thông báo và nghiệp vụ gửi nó
     * cùng được lưu hoặc cùng bị hủy. Tiêu đề là nhãn của loại thông báo; nội dung dài hơn 500 ký tự bị cắt.
     */
    @Transactional
    public Notification notify(
            Long userId, NotificationType type, String content, NotificationRefType refType, Long refId
    ) {
        return notifications.save(new Notification(userId, type, type.label(), truncate(content), refType, refId));
    }

    /** NT.1: danh sách của tôi, mới nhất trước; isRead null nghĩa là không lọc. */
    @Transactional(readOnly = true)
    public NotificationPage list(String email, Boolean isRead, Integer page, Integer size) {
        int pageNumber = page == null ? 1 : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 1 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw new InvalidNotificationQueryException();
        }
        Long userId = userId(email);
        PageRequest request = PageRequest.of(pageNumber - 1, pageSize);
        Page<Notification> result = isRead == null
                ? notifications.findMine(userId, request)
                : notifications.findMineByRead(userId, isRead, request);
        return new NotificationPage(
                result.getContent().stream().map(NotificationResponse::of).toList(),
                pageNumber, pageSize, result.getTotalElements(), result.getTotalPages());
    }

    /** NT.2: số thông báo chưa đọc, hiển thị trên chuông. */
    @Transactional(readOnly = true)
    public long unreadCount(String email) {
        return notifications.countByUserIdAndRead(userId(email), false);
    }

    /** NT.3: đánh dấu một thông báo đã đọc. Thông báo của người khác coi như không tồn tại (404). */
    @Transactional
    public void markRead(String email, Long id) {
        Notification notification = notifications.findByIdAndUserId(id, userId(email))
                .orElseThrow(NotificationNotFoundException::new);
        notification.markRead();
        notifications.save(notification);
    }

    /** NT.4: đánh dấu tất cả thông báo của tôi đã đọc. */
    @Transactional
    public void markAllRead(String email) {
        notifications.markAllRead(userId(email));
    }

    private Long userId(String email) {
        return users.findByEmail(email).map(User::getId).orElseThrow();
    }

    private static String truncate(String content) {
        if (content == null || content.length() <= MAX_CONTENT_LENGTH) {
            return content;
        }
        return content.substring(0, MAX_CONTENT_LENGTH - 1) + "…";
    }
}
