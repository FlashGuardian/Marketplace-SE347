package com.marketplace.audit.repository;

import com.marketplace.audit.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            select a from AuditLog a
            where (:query is null
                   or lower(a.action) like :query escape '!'
                   or lower(coalesce(a.reason, '')) like :query escape '!')
              and (:adminId is null or a.adminId = :adminId)
              and (:targetType is null or a.targetType = :targetType)
              and (:targetId is null or a.targetId = :targetId)
              and (:from is null or a.createdAt >= :from)
              and (:to is null or a.createdAt <= :to)
            """)
    Page<AuditLog> search(
            @Param("query") String query,
            @Param("adminId") Long adminId,
            @Param("targetType") AuditLog.TargetType targetType,
            @Param("targetId") Long targetId,
            @Param("from") java.time.LocalDateTime from,
            @Param("to") java.time.LocalDateTime to,
            Pageable pageable
    );
}
