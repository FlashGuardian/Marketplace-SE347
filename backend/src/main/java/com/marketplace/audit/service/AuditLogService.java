package com.marketplace.audit.service;

import com.marketplace.audit.model.AuditLog;
import com.marketplace.audit.repository.AuditLogRepository;
import com.marketplace.audit.dto.AuditLogPage;
import com.marketplace.audit.dto.AuditLogResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

/** Ghi nhật ký thao tác của Admin. Dùng chung cho các UC Admin khác (UC18, UC20, UC21). */
@Service
public class AuditLogService {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;
    private static final int MAX_QUERY_LENGTH = 100;
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "action", "action",
            "adminId", "adminId",
            "targetType", "targetType",
            "targetId", "targetId"
    );

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(Long adminId, String action, AuditLog.TargetType targetType, Long targetId, String reason) {
        auditLogRepository.save(new AuditLog(adminId, action, targetType, targetId, reason));
    }

    @Transactional(readOnly = true)
    public AuditLogPage list(
            Integer page,
            Integer size,
            String query,
            Long adminId,
            AuditLog.TargetType targetType,
            Long targetId,
            LocalDateTime from,
            LocalDateTime to,
            String sortBy,
            String sortDirection
    ) {
        int pageNumber = page == null ? 1 : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 1 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw new InvalidAuditLogQueryException(
                    "Tham số phân trang không hợp lệ: page từ 1 trở lên, size từ 1 đến 50."
            );
        }
        if ((adminId != null && adminId < 1) || (targetId != null && targetId < 1)) {
            throw new InvalidAuditLogQueryException("ID quản trị viên và đối tượng phải lớn hơn 0.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidAuditLogQueryException("Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc.");
        }

        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (normalizedQuery.length() > MAX_QUERY_LENGTH) {
            throw new InvalidAuditLogQueryException("Từ khóa tìm kiếm không được vượt quá 100 ký tự.");
        }
        String searchPattern = normalizedQuery.isEmpty()
                ? null
                : "%" + escapeLikeWildcards(normalizedQuery) + "%";

        String field = SORT_FIELDS.get(sortBy == null || sortBy.isBlank() ? "createdAt" : sortBy);
        if (field == null) {
            throw new InvalidAuditLogQueryException(
                    "sortBy chỉ hỗ trợ createdAt, action, adminId, targetType hoặc targetId."
            );
        }
        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(
                    sortDirection == null || sortDirection.isBlank() ? "DESC" : sortDirection
            );
        } catch (IllegalArgumentException exception) {
            throw new InvalidAuditLogQueryException("sortDirection chỉ chấp nhận ASC hoặc DESC.");
        }

        PageRequest request = PageRequest.of(
                pageNumber - 1,
                pageSize,
                Sort.by(direction, field).and(Sort.by(direction, "id"))
        );
        Page<AuditLog> result = auditLogRepository.search(
                searchPattern, adminId, targetType, targetId, from, to, request
        );
        return new AuditLogPage(
                result.getContent().stream().map(AuditLogResponse::from).toList(),
                pageNumber,
                pageSize,
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private static String escapeLikeWildcards(String query) {
        return query.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
