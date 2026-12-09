package com.marketplace.order.service;

import org.springframework.http.HttpStatus;

import java.util.Collection;
import java.util.List;

public class PurchaseException extends RuntimeException {

    private final Code code;
    private final List<Long> productIds;

    public PurchaseException(Code code) {
        this(code, List.of());
    }

    public PurchaseException(Code code, Collection<Long> productIds) {
        super(code.message);
        this.code = code;
        this.productIds = List.copyOf(productIds);
    }

    public String getCode() {
        return code.name();
    }

    public HttpStatus getStatus() {
        return code.status;
    }

    public List<Long> getProductIds() {
        return productIds;
    }

    public enum Code {
        PRODUCTS_UNAVAILABLE(HttpStatus.CONFLICT, "Có sản phẩm không còn sẵn sàng để đặt"),
        OWN_PRODUCT(HttpStatus.CONFLICT, "Không thể mua sản phẩm của chính bạn"),
        IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT, "Idempotency-Key đã dùng cho một yêu cầu khác"),
        VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu đặt hàng không hợp lệ"),
        ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng");

        private final HttpStatus status;
        private final String message;

        Code(HttpStatus status, String message) {
            this.status = status;
            this.message = message;
        }
    }
}
