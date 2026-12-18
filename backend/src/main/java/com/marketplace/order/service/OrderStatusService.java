package com.marketplace.order.service;

import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.model.OrderStatusHistory;
import com.marketplace.order.repository.OrderItemRepository;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.repository.OrderStatusHistoryRepository;
import com.marketplace.notification.service.OrderNotifier;
import com.marketplace.product.model.Product;
import com.marketplace.product.repository.MyProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class OrderStatusService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OrderItemRepository orderItemRepository;
    private final MyProductRepository productRepository;
    private OrderNotifier notifier;

    public OrderStatusService(
            OrderRepository orderRepository,
            OrderStatusHistoryRepository historyRepository,
            OrderItemRepository orderItemRepository,
            MyProductRepository productRepository
    ) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
    }

    /** Tùy chọn để các kiểm thử service không cần khởi chạy Spring. */
    @Autowired(required = false)
    void setNotifier(OrderNotifier notifier) {
        this.notifier = notifier;
    }

    @Transactional
    public OrderStatusHistory transition(Long orderId, Long actorUserId, OrderStatus to, String reason) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        OrderStatus from = order.getStatus();

        if (!from.canTransitionTo(to)) {
            throw new InvalidTransitionException();
        }
        validateActor(order, from, to, actorUserId);
        if ((to == OrderStatus.CANCELLED || to == OrderStatus.REJECTED)
                && (reason == null || reason.isBlank())) {
            throw new ReasonRequiredException();
        }

        LocalDateTime changedAt = LocalDateTime.now();
        order.transitionTo(to, actorUserId, reason, changedAt);
        OrderStatusHistory history = new OrderStatusHistory(
                orderId, from, to, actorUserId, reason, changedAt
        );
        OrderStatusHistory saved = historyRepository.save(history);
        if (to == OrderStatus.CANCELLED || to == OrderStatus.REJECTED) {
            orderItemRepository.findProductIdsByOrderId(orderId)
                    .forEach(productId -> productRepository.updateStatus(
                            productId,
                            Product.ProductStatus.SELLING.name(),
                            null
                    ));
        }
        if (notifier != null) {
            notifier.onTransition(order, from, to, actorUserId, reason);
        }
        return saved;
    }

    private void validateActor(Order order, OrderStatus from, OrderStatus to, Long actorUserId) {
        boolean allowed = switch (from) {
            case PENDING -> {
                if (to == OrderStatus.CONFIRMED || to == OrderStatus.REJECTED) {
                    yield actorUserId != null && actorUserId.equals(order.getSellerId());
                }
                if (to == OrderStatus.CANCELLED) {
                    yield actorUserId == null
                            || actorUserId.equals(order.getBuyerId())
                            || actorUserId.equals(order.getSellerId());
                }
                yield false;
            }
            case CONFIRMED -> (to == OrderStatus.CANCELLED && actorUserId == null)
                    || (to == OrderStatus.CANCELLED && actorUserId != null
                    && (actorUserId.equals(order.getBuyerId()) || actorUserId.equals(order.getSellerId())))
                    || (to == OrderStatus.SHIPPING && actorUserId != null
                    && actorUserId.equals(order.getSellerId()));
            case SHIPPING -> actorUserId != null && actorUserId.equals(order.getBuyerId());
            case COMPLETED, REJECTED, CANCELLED -> false;
        };

        if (!allowed) {
            throw new ActorNotAllowedException();
        }
    }
}
