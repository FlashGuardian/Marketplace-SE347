package com.marketplace.notification;

import com.marketplace.notification.model.Notification;
import com.marketplace.notification.repository.NotificationRepository;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.service.OrderStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** OrderStatusService thật + cơ sở dữ liệu: đổi trạng thái đơn tạo đúng thông báo trong cùng giao dịch. */
@SpringBootTest
class OrderNotificationIntegrationTest {

    static final long BUYER = 701L;
    static final long SELLER = 702L;

    @Autowired OrderRepository orders;
    @Autowired OrderStatusService orderStatusService;
    @Autowired NotificationRepository notifications;

    Long orderId;

    @BeforeEach
    void setUp() {
        notifications.deleteAll();
        Order order = orders.save(new Order("NT" + (System.nanoTime() % 100000000L), BUYER, SELLER, "Người nhận", "0900000000", "Địa chỉ",
                Order.DeliveryMethod.MEET, BigDecimal.TEN, LocalDateTime.now().plusDays(2)));
        orderId = order.getId();
    }

    List<Notification> of(long userId) {
        return notifications.findAll().stream().filter(n -> n.getUserId() == userId).toList();
    }

    @Test
    void confirmingAnOrderNotifiesTheBuyerOnly() {
        orderStatusService.transition(orderId, SELLER, OrderStatus.CONFIRMED, null);

        assertThat(of(BUYER)).hasSize(1);
        assertThat(of(BUYER).get(0).getType()).isEqualTo("ORDER_CONFIRMED");
        assertThat(of(BUYER).get(0).getRefId()).isEqualTo(orderId);
        assertThat(of(SELLER)).isEmpty();
    }

    @Test
    void theSystemCancellingAnExpiredOrderNotifiesBothParties() {
        orderStatusService.transition(orderId, null, OrderStatus.CANCELLED, "Quá hạn 48 giờ");

        assertThat(of(BUYER)).extracting(Notification::getType).containsExactly("ORDER_CANCELLED");
        assertThat(of(SELLER)).extracting(Notification::getType).containsExactly("ORDER_CANCELLED");
    }

    @Test
    void aUserCancellationNotifiesBothParties() {
        orderStatusService.transition(orderId, BUYER, OrderStatus.CANCELLED, "Đổi ý");

        assertThat(of(BUYER)).extracting(Notification::getType).containsExactly("ORDER_CANCELLED");
        assertThat(of(SELLER)).extracting(Notification::getType).containsExactly("ORDER_CANCELLED");
    }

    @Test
    void aRejectionNotifiesOnlyTheBuyer() {
        orderStatusService.transition(orderId, SELLER, OrderStatus.REJECTED, "Không còn hàng");

        assertThat(of(BUYER)).extracting(Notification::getType).containsExactly("ORDER_REJECTED");
        assertThat(of(SELLER)).isEmpty();
    }

    @Test
    void aRejectedTransitionLeavesNoNotificationBehind() {
        try {
            orderStatusService.transition(orderId, BUYER, OrderStatus.CONFIRMED, null);
        } catch (RuntimeException expected) {
            // người mua không được xác nhận đơn
        }
        assertThat(notifications.count()).isZero();
    }
}
