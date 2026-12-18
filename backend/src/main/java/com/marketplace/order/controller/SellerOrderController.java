package com.marketplace.order.controller;

import com.marketplace.order.model.OrderPartResponse;
import com.marketplace.order.model.OrderStatusHistoryResponse;
import com.marketplace.order.model.SellerPartSummaryResponse;
import com.marketplace.order.service.OrderQueryService;
import com.marketplace.catalog.dto.PageResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class SellerOrderController {

    private final OrderQueryService orderQueryService;

    public SellerOrderController(OrderQueryService orderQueryService) {
        this.orderQueryService = orderQueryService;
    }

    @GetMapping("/seller-parts")
    public PageResponse<SellerPartSummaryResponse> listSellerParts(
            Authentication authentication,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return orderQueryService.listSellerParts(authentication.getName(), page, size);
    }

    @GetMapping("/parts/{partId}")
    public OrderPartResponse getPart(Authentication authentication, @PathVariable Long partId) {
        return orderQueryService.getPart(authentication.getName(), partId);
    }

    @GetMapping("/parts/{partId}/history")
    public List<OrderStatusHistoryResponse> getHistory(Authentication authentication, @PathVariable Long partId) {
        return orderQueryService.getHistory(authentication.getName(), partId);
    }
}
