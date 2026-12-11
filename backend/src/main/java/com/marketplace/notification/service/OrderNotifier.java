package com.marketplace.notification.service;

import com.marketplace.notification.model.NotificationRefType;
import com.marketplace.notification.model.NotificationType;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import org.springframework.stereotype.Component;

/**
 * Gửi thông báo khi đơn hàng đổi trạng thái (bảng chuyển trạng thái mục 3.1 của tài liệu API).
 * Được OrderStatusService gọi trong cùng giao dịch với việc đổi trạng thái.
 */
@Component
public class OrderNotifier {

    private final NotificationService notifications;

    public OrderNotifier(NotificationService notifications) {
        this.notifications = notifications;
    }

    /** UC10: người mua tạo đơn, báo người bán. Chưa có luồng tạo đơn nên UC10 gọi hàm này khi làm xong. */
    public void onCreated(Order order) {
        send(order.getSellerId(), NotificationType.ORDER_CREATED, order,
                "Đơn " + order.getOrderCode() + " đang chờ bạn xác nhận.");
    }

    /**
     * @param actorUserId người thực hiện; null là hệ thống (tự hủy đơn quá hạn).
     */
    public void onTransition(Order order, OrderStatus from, OrderStatus to, Long actorUserId, String reason) {
        String code = order.getOrderCode();
        switch (to) {
            case CONFIRMED -> send(order.getBuyerId(), NotificationType.ORDER_CONFIRMED, order,
                    "Đơn " + code + " đã được người bán xác nhận.");
            case REJECTED -> send(order.getBuyerId(), NotificationType.ORDER_REJECTED, order,
                    "Đơn " + code + " bị người bán từ chối" + because(reason) + ".");
            case SHIPPING -> sendToOthers(order, actorUserId, NotificationType.ORDER_SHIPPING,
                    "Đơn " + code + " đang giao nhận.");
            case COMPLETED -> {
                send(order.getBuyerId(), NotificationType.ORDER_COMPLETED, order,
                        "Đơn " + code + " đã hoàn thành. Bạn có thể đánh giá giao dịch trong 7 ngày.");
                send(order.getSellerId(), NotificationType.ORDER_COMPLETED, order,
                        "Đơn " + code + " đã hoàn thành.");
            }
            case CANCELLED -> {
                String content = "Đơn " + code + " đã bị hủy" + because(reason) + ".";
                send(order.getBuyerId(), NotificationType.ORDER_CANCELLED, order, content);
                send(order.getSellerId(), NotificationType.ORDER_CANCELLED, order, content);
            }
            default -> {
                // PENDING không phải đích của một lần chuyển; không có thông báo.
            }
        }
    }

    private void sendToOthers(Order order, Long actorUserId, NotificationType type, String content) {
        boolean byBuyer = actorUserId != null && actorUserId.equals(order.getBuyerId());
        boolean bySeller = actorUserId != null && actorUserId.equals(order.getSellerId());
        if (!byBuyer) {
            send(order.getBuyerId(), type, order, content);
        }
        if (!bySeller) {
            send(order.getSellerId(), type, order, content);
        }
    }

    private void send(Long userId, NotificationType type, Order order, String content) {
        notifications.notify(userId, type, content, NotificationRefType.ORDER, order.getId());
    }

    private static String because(String reason) {
        return reason == null || reason.isBlank() ? "" : ": " + reason.trim();
    }
}
