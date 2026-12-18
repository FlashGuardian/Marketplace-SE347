package com.marketplace.report.dto;

import com.marketplace.report.model.ReportAction;
import com.marketplace.report.model.ReportResult;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body của PATCH /api/admin/reports/{id}/handle (UC21). Ghi chú xử lý là bắt buộc (UC21 E2).
 * actionTaken để trống nghĩa là NONE. REMOVE_PRODUCT chưa hỗ trợ ở đây, Admin gỡ sản phẩm ở UC20.
 */
public record HandleReportRequest(
        @NotNull(message = "Cần chọn kết quả xử lý (VALID hoặc REJECTED).")
        ReportResult result,

        ReportAction actionTaken,

        @NotBlank(message = "Cần nhập ghi chú xử lý.")
        @Size(max = 1000, message = "Ghi chú xử lý tối đa 1000 ký tự.")
        String handlerNote
) {
}
