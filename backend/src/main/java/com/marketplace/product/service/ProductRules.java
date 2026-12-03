package com.marketplace.product.service;

import org.springframework.http.HttpStatus;

import java.util.Set;

/** Quy tắc kiểm tra dữ liệu sản phẩm dùng chung cho UC06 (đăng bán) và UC07 (chỉnh sửa). */
final class ProductRules {

    static final long MAX_PRICE = 999_999_999_999L; // DECIMAL(12,0)
    private static final Set<String> CONDITIONS = Set.of("LIKE_NEW", "GOOD", "FAIR", "POOR");

    private ProductRules() {
    }

    static String required(String value, String label, int max) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw bad("INVALID_REQUEST", label + " không được để trống.");
        }
        if (trimmed.length() > max) {
            throw bad("INVALID_REQUEST", label + " tối đa " + max + " ký tự.");
        }
        return trimmed;
    }

    static String optional(String value, String label, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw bad("INVALID_REQUEST", label + " tối đa " + max + " ký tự.");
        }
        return trimmed;
    }

    static long price(Long price) {
        if (price == null || price <= 0 || price > MAX_PRICE) {
            throw bad("INVALID_PRICE", "Giá phải lớn hơn 0 và không vượt quá " + MAX_PRICE + " đồng.");
        }
        return price;
    }

    static String condition(String conditionLevel) {
        if (conditionLevel == null || !CONDITIONS.contains(conditionLevel)) {
            throw bad("INVALID_REQUEST", "Tình trạng sản phẩm không hợp lệ.");
        }
        return conditionLevel;
    }

    static ProductApiException bad(String code, String message) {
        return new ProductApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    static ProductApiException conflict(String code, String message) {
        return new ProductApiException(HttpStatus.CONFLICT, code, message);
    }
}
