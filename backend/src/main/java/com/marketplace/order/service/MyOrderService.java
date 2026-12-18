package com.marketplace.order.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.InvalidCredentialsException;
import com.marketplace.order.dto.MyOrderResponse;
import com.marketplace.order.dto.OrderItemResponse;
import com.marketplace.order.dto.OrderParty;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderItem;
import com.marketplace.order.repository.OrderItemRepository;
import com.marketplace.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MyOrderService {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public MyOrderService(
            UserRepository userRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository
    ) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Transactional(readOnly = true)
    public List<MyOrderResponse> list(String email, OrderParty party) {
        Long userId = userRepository.findByEmail(email)
                .map(User::getId)
                .orElseThrow(InvalidCredentialsException::new);
        List<Order> orders = party == OrderParty.SELLER
                ? orderRepository.findBySellerIdOrderByCreatedAtDescIdDesc(userId)
                : orderRepository.findByBuyerIdOrderByCreatedAtDescIdDesc(userId);
        if (orders.isEmpty()) {
            return List.of();
        }

        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        Map<Long, List<OrderItemResponse>> itemsByOrder = orderItemRepository
                .findByOrderIdInOrderByIdAsc(orderIds)
                .stream()
                .collect(Collectors.groupingBy(
                        OrderItem::getOrderId,
                        Collectors.mapping(
                                item -> new OrderItemResponse(
                                        item.getProductId(),
                                        item.getProductName(),
                                        item.getUnitPrice()
                                ),
                                Collectors.toList()
                        )
                ));

        return orders.stream()
                .map(order -> toResponse(order, itemsByOrder.getOrDefault(order.getId(), List.of())))
                .toList();
    }

    private static MyOrderResponse toResponse(Order order, List<OrderItemResponse> items) {
        return new MyOrderResponse(
                order.getId(),
                order.getOrderCode(),
                order.getStatus(),
                order.getStatus().getLabel(),
                order.getTotalAmount(),
                order.getExpiresAt(),
                order.getCompletedAt(),
                order.getRejectReason(),
                order.getCancelReason(),
                items
        );
    }

}
