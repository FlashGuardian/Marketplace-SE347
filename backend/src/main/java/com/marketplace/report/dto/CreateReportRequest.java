package com.marketplace.report.dto;

import com.marketplace.report.model.ReportReason;
import com.marketplace.report.model.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body của POST /api/reports (UC17.1). productId dùng khi báo cáo sản phẩm, reportedUserId khi báo cáo người dùng. */
public record CreateReportRequest(
        @NotNull(message = "Cần chọn loại đối tượng báo cáo (PRODUCT hoặc USER).")
        ReportTargetType targetType,

        Long productId,

        Long reportedUserId,

        @NotNull(message = "Cần chọn lý do báo cáo.")
        ReportReason reason,

        @Size(max = 1000, message = "Nội dung bổ sung tối đa 1000 ký tự.")
        String description
) {
}
