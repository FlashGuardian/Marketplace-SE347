package com.marketplace.order.controller;

import com.marketplace.catalog.dto.PageResponse;
import com.marketplace.order.model.PurchaseRequest;
import com.marketplace.order.model.PurchaseResponse;
import com.marketplace.order.model.PurchaseSummaryResponse;
import com.marketplace.order.service.OrderQueryService;
import com.marketplace.order.service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class PurchaseController {

    private final PurchaseService purchaseService;
    private final OrderQueryService orderQueryService;

    public PurchaseController(PurchaseService purchaseService, OrderQueryService orderQueryService) {
        this.purchaseService = purchaseService;
        this.orderQueryService = orderQueryService;
    }

    @PostMapping("/purchases")
    public ResponseEntity<PurchaseResponse> createPurchase(
            Authentication authentication,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PurchaseRequest request
    ) {
        PurchaseService.Result result = purchaseService.createPurchase(authentication.getName(), request, idempotencyKey);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.response());
    }

    @GetMapping("/purchases")
    public PageResponse<PurchaseSummaryResponse> listPurchases(
            Authentication authentication,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return orderQueryService.listBuyerPurchases(authentication.getName(), page, size);
    }

    @GetMapping("/purchases/{purchaseId}")
    public PurchaseResponse getPurchase(Authentication authentication, @PathVariable Long purchaseId) {
        return orderQueryService.getPurchaseForBuyer(authentication.getName(), purchaseId);
    }
}
