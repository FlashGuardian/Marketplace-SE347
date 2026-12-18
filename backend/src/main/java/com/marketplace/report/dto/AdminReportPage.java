package com.marketplace.report.dto;

import java.util.List;

public record AdminReportPage(List<AdminReportResponse> items, int page, int size, long totalItems, int totalPages) {
}
