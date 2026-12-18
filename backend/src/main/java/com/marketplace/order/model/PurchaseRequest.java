package com.marketplace.order.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PurchaseRequest(
        @NotNull PurchaseSource source,
        @NotEmpty @Size(max = 50) List<@NotNull Long> productIds,
        @NotBlank @Size(max = 100) String receiverName,
        @NotBlank @Size(max = 15) String receiverPhone,
        @NotBlank @Size(max = 255) String receiverAddress,
        @NotNull Order.DeliveryMethod deliveryMethod,
        @Size(max = 500) String note
) {

    public enum PurchaseSource {
        CART,
        BUY_NOW
    }
}
