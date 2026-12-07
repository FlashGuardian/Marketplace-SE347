package com.marketplace.review.service;

import org.springframework.http.HttpStatus;

/** Lỗi nghiệp vụ của đánh giá, trả về dạng {code, message}. */
public class ReviewException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private ReviewException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    public static ReviewException unauthorized() {
        return new ReviewException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Bạn cần đăng nhập để thực hiện thao tác này.");
    }

    public static ReviewException ratingRequired() {
        return new ReviewException(HttpStatus.BAD_REQUEST, "RATING_REQUIRED", "Vui lòng chọn số sao từ 1 đến 5.");
    }

    public static ReviewException commentTooLong() {
        return new ReviewException(HttpStatus.BAD_REQUEST, "COMMENT_TOO_LONG", "Nhận xét tối đa 500 ký tự.");
    }

    public static ReviewException invalidPagination() {
        return new ReviewException(HttpStatus.BAD_REQUEST, "INVALID_PAGINATION",
                "Tham số phân trang không hợp lệ: page từ 1 trở lên, size từ 1 đến 50.");
    }

    public static ReviewException notOrderParty() {
        return new ReviewException(HttpStatus.FORBIDDEN, "NOT_ORDER_PARTY", "Bạn không phải bên mua hoặc bên bán của đơn này.");
    }

    public static ReviewException orderNotFound() {
        return new ReviewException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.");
    }

    public static ReviewException userNotFound() {
        return new ReviewException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng.");
    }

    public static ReviewException notReviewed() {
        return new ReviewException(HttpStatus.NOT_FOUND, "NOT_REVIEWED", "Bạn chưa đánh giá đơn này.");
    }

    public static ReviewException orderNotCompleted() {
        return new ReviewException(HttpStatus.CONFLICT, "ORDER_NOT_COMPLETED", "Chỉ đánh giá được đơn đã hoàn thành.");
    }

    public static ReviewException reviewExpired() {
        return new ReviewException(HttpStatus.CONFLICT, "REVIEW_EXPIRED", "Đã quá 7 ngày kể từ khi đơn hoàn thành nên không thể đánh giá.");
    }

    public static ReviewException alreadyReviewed() {
        return new ReviewException(HttpStatus.CONFLICT, "ALREADY_REVIEWED", "Bạn đã đánh giá đơn này rồi.");
    }
}
