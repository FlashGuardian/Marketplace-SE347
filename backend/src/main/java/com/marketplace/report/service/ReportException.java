package com.marketplace.report.service;

import org.springframework.http.HttpStatus;

/** Lỗi nghiệp vụ của báo cáo, trả về dạng {code, message}. */
public class ReportException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private ReportException(HttpStatus status, String code, String message) {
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

    public static ReportException validation(String message) {
        return new ReportException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    public static ReportException selfReport() {
        return new ReportException(HttpStatus.BAD_REQUEST, "SELF_REPORT", "Bạn không thể báo cáo chính mình hoặc sản phẩm của mình.");
    }

    public static ReportException productNotFound() {
        return new ReportException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Không tìm thấy sản phẩm.");
    }

    public static ReportException userNotFound() {
        return new ReportException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng.");
    }

    public static ReportException duplicatePending() {
        return new ReportException(HttpStatus.CONFLICT, "DUPLICATE_PENDING_REPORT",
                "Bạn đã báo cáo đối tượng này và báo cáo vẫn đang chờ xử lý.");
    }

    public static ReportException reportNotFound() {
        return new ReportException(HttpStatus.NOT_FOUND, "REPORT_NOT_FOUND", "Không tìm thấy báo cáo.");
    }

    public static ReportException alreadyHandled() {
        return new ReportException(HttpStatus.CONFLICT, "REPORT_ALREADY_HANDLED", "Báo cáo này đã được xử lý.");
    }
}
