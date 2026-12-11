package com.marketplace.audit.dto;

import com.marketplace.audit.model.AuditLog;

import java.time.LocalDateTime;

public record AuditLogResponse(
        Long id,
        Long adminId,
        String action,
        AuditLog.TargetType targetType,
        Long targetId,
        String reason,
        LocalDateTime createdAt
) {
    public static AuditLogResponse from(AuditLog auditLog) {
        return new AuditLogResponse(
                auditLog.getId(),
                auditLog.getAdminId(),
                auditLog.getAction(),
                auditLog.getTargetType(),
                auditLog.getTargetId(),
                auditLog.getReason(),
                auditLog.getCreatedAt()
        );
    }
}
