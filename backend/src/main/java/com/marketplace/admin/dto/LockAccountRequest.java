package com.marketplace.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LockAccountRequest(
        @NotBlank(message = "lockReason is required")
        @Size(max = 500, message = "lockReason must not exceed 500 characters")
        String lockReason
) {
    public LockAccountRequest {
        if (lockReason != null) {
            lockReason = lockReason.trim();
        }
    }
}
