package com.marketplace.order.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.InvalidCredentialsException;
import com.marketplace.order.dto.OrderDecisionResponse;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.model.OrderStatusHistory;
import org.springframework.stereotype.Service;

@Service
public class OrderDecisionService {

    private final UserRepository userRepository;
    private final OrderStatusService orderStatusService;

    public OrderDecisionService(UserRepository userRepository, OrderStatusService orderStatusService) {
        this.userRepository = userRepository;
        this.orderStatusService = orderStatusService;
    }

    public OrderDecisionResponse accept(Long orderId, String sellerEmail) {
        return decide(orderId, sellerEmail, OrderStatus.CONFIRMED, null);
    }

    public OrderDecisionResponse reject(Long orderId, String sellerEmail, String reason) {
        return decide(orderId, sellerEmail, OrderStatus.REJECTED, reason == null ? null : reason.trim());
    }

    public OrderDecisionResponse cancel(Long orderId, String userEmail, String reason) {
        return decide(orderId, userEmail, OrderStatus.CANCELLED, reason == null ? null : reason.trim());
    }

    public OrderDecisionResponse ship(Long orderId, String sellerEmail) {
        return decide(orderId, sellerEmail, OrderStatus.SHIPPING, null);
    }

    public OrderDecisionResponse markReceived(Long orderId, String buyerEmail) {
        return decide(orderId, buyerEmail, OrderStatus.COMPLETED, null);
    }

    private OrderDecisionResponse decide(Long orderId, String actorEmail, OrderStatus status, String reason) {
        Long actorId = userRepository.findByEmail(actorEmail)
                .map(User::getId)
                .orElseThrow(InvalidCredentialsException::new);
        OrderStatusHistory history = orderStatusService.transition(orderId, actorId, status, reason);
        return OrderDecisionResponse.from(history);
    }
}
