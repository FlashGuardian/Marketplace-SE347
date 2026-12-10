package com.marketplace.notification;

import com.marketplace.notification.model.NotificationRefType;
import com.marketplace.notification.model.NotificationType;
import com.marketplace.notification.service.NotificationService;
import com.marketplace.notification.service.OrderNotifier;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Ai nhận thông báo nào khi đơn đổi trạng thái (bảng chuyển trạng thái mục 3.1), không cần Spring hay cơ sở dữ liệu. */
class OrderNotifierTest {

    static final long BUYER = 10L;
    static final long SELLER = 20L;

    NotificationService notifications;
    OrderNotifier notifier;
    Order order;

    @BeforeEach
    void setUp() {
        notifications = mock(NotificationService.class);
        notifier = new OrderNotifier(notifications);
        order = new Order("DH001", BUYER, SELLER, "Người nhận", "0900000000", "Địa chỉ",
                Order.DeliveryMethod.MEET, BigDecimal.TEN, LocalDateTime.now().plusDays(2));
    }

    void expectRecipients(NotificationType type, long... userIds) {
        for (long userId : userIds) {
            verify(notifications).notify(eq(userId), eq(type), any(), eq(NotificationRefType.ORDER), any());
        }
        verify(notifications, times(userIds.length)).notify(anyLong(), eq(type), any(), any(), any());
    }

    @Test
    void creatingAnOrderNotifiesTheSeller() {
        notifier.onCreated(order);
        expectRecipients(NotificationType.ORDER_CREATED, SELLER);
    }

    @Test
    void confirmingNotifiesTheBuyer() {
        notifier.onTransition(order, OrderStatus.PENDING, OrderStatus.CONFIRMED, SELLER, null);
        expectRecipients(NotificationType.ORDER_CONFIRMED, BUYER);
    }

    @Test
    void rejectingNotifiesTheBuyerWithTheReason() {
        notifier.onTransition(order, OrderStatus.PENDING, OrderStatus.REJECTED, SELLER, "Hết hàng");

        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(notifications).notify(eq(BUYER), eq(NotificationType.ORDER_REJECTED), content.capture(), any(), any());
        assertThat(content.getValue()).contains("DH001").contains("Hết hàng");
    }

    @Test
    void shippingNotifiesTheOtherParty() {
        notifier.onTransition(order, OrderStatus.CONFIRMED, OrderStatus.SHIPPING, SELLER, null);
        expectRecipients(NotificationType.ORDER_SHIPPING, BUYER);
    }

    @Test
    void shippingStartedByTheBuyerNotifiesTheSeller() {
        notifier.onTransition(order, OrderStatus.CONFIRMED, OrderStatus.SHIPPING, BUYER, null);
        expectRecipients(NotificationType.ORDER_SHIPPING, SELLER);
    }

    @Test
    void completingNotifiesBothAndRemindsTheBuyerToReview() {
        notifier.onTransition(order, OrderStatus.SHIPPING, OrderStatus.COMPLETED, BUYER, null);

        expectRecipients(NotificationType.ORDER_COMPLETED, BUYER, SELLER);
        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(notifications).notify(eq(BUYER), eq(NotificationType.ORDER_COMPLETED), content.capture(), any(), any());
        assertThat(content.getValue()).contains("đánh giá");
    }

    @Test
    void aCancelNotifiesBothParties() {
        notifier.onTransition(order, OrderStatus.PENDING, OrderStatus.CANCELLED, BUYER, "Đổi ý");
        expectRecipients(NotificationType.ORDER_CANCELLED, BUYER, SELLER);
    }

    @Test
    void aCancelByTheSellerNotifiesBothParties() {
        notifier.onTransition(order, OrderStatus.CONFIRMED, OrderStatus.CANCELLED, SELLER, "Không gặp được");
        expectRecipients(NotificationType.ORDER_CANCELLED, BUYER, SELLER);
    }

    @Test
    void aSystemCancelAndAnAdminCancelNotifyBothParties() {
        notifier.onTransition(order, OrderStatus.PENDING, OrderStatus.CANCELLED, null, "Quá hạn 48 giờ");
        expectRecipients(NotificationType.ORDER_CANCELLED, BUYER, SELLER);
    }

    @Test
    void anAdminCancelNotifiesBothParties() {
        notifier.onTransition(order, OrderStatus.PENDING, OrderStatus.CANCELLED, 99L, "Sản phẩm bị gỡ");
        expectRecipients(NotificationType.ORDER_CANCELLED, BUYER, SELLER);
    }

    @Test
    void aCancelWithoutAReasonStillReadsWell() {
        notifier.onTransition(order, OrderStatus.PENDING, OrderStatus.CANCELLED, BUYER, "  ");
        expectRecipients(NotificationType.ORDER_CANCELLED, BUYER, SELLER);

        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(notifications).notify(eq(BUYER), eq(NotificationType.ORDER_CANCELLED), content.capture(), any(), any());
        assertThat(content.getValue()).isEqualTo("Đơn DH001 đã bị hủy.");
    }

    @Test
    void anOrderThatStaysPendingSendsNothing() {
        notifier.onTransition(order, OrderStatus.PENDING, OrderStatus.PENDING, BUYER, null);
        verifyNoInteractions(notifications);
        verify(notifications, never()).notify(anyLong(), any(), any(), any(), any());
    }
}
