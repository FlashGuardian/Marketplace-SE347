package com.marketplace.audit.dto;

import java.util.List;

public record AuditLogPage(
        List<AuditLogResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
