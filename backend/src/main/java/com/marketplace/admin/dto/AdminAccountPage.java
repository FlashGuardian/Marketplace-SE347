package com.marketplace.admin.dto;

import java.util.List;

public record AdminAccountPage(
        List<AdminAccountResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
