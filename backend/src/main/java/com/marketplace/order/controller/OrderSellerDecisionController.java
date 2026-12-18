package com.marketplace.order.controller;

import com.marketplace.order.dto.CancelOrderRequest;
import com.marketplace.order.dto.OrderDecisionResponse;
import com.marketplace.order.dto.RejectOrderRequest;
import com.marketplace.order.service.OrderDecisionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderSellerDecisionController {

    private final OrderDecisionService orderDecisionService;

    public OrderSellerDecisionController(OrderDecisionService orderDecisionService) {
        this.orderDecisionService = orderDecisionService;
    }

    @PostMapping("/{orderId}/accept")
    public ResponseEntity<OrderDecisionResponse> accept(
            Authentication authentication,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(orderDecisionService.accept(orderId, authentication.getName()));
    }

    @PostMapping("/{orderId}/reject")
    public ResponseEntity<OrderDecisionResponse> reject(
            Authentication authentication,
            @PathVariable Long orderId,
            @Valid @RequestBody RejectOrderRequest request
    ) {
        return ResponseEntity.ok(orderDecisionService.reject(
                orderId,
                authentication.getName(),
                request.reason()
        ));
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<OrderDecisionResponse> cancel(
            Authentication authentication,
            @PathVariable Long orderId,
            @Valid @RequestBody CancelOrderRequest request
    ) {
        return ResponseEntity.ok(orderDecisionService.cancel(
                orderId,
                authentication.getName(),
                request.reason()
        ));
    }

    @PostMapping("/{orderId}/ship")
    public ResponseEntity<OrderDecisionResponse> ship(
            Authentication authentication,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(orderDecisionService.ship(orderId, authentication.getName()));
    }

    @PostMapping("/{orderId}/received")
    public ResponseEntity<OrderDecisionResponse> markReceived(
            Authentication authentication,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(orderDecisionService.markReceived(orderId, authentication.getName()));
    }
}
