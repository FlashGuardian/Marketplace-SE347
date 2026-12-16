package com.marketplace.report.dto;

import com.marketplace.report.model.ReportAction;
import com.marketplace.report.model.ReportReason;
import com.marketplace.report.model.ReportResult;
import com.marketplace.report.model.ReportStatus;
import com.marketplace.report.model.ReportTargetType;

import java.time.LocalDateTime;

/** Một báo cáo trong màn hình Admin (UC21): kèm tên người báo cáo và tên đối tượng bị báo cáo. */
public record AdminReportResponse(
        Long id,
        ReportTargetType targetType,
        ReportReason reason,
        String description,
        ReportStatus status,
        LocalDateTime createdAt,
        Long reporterId,
        String reporterName,
        Long productId,
        String productName,
        Long reportedUserId,
        String reportedUserName,
        ReportResult result,
        ReportAction actionTaken,
        String handlerNote,
        LocalDateTime handledAt
) {
}
