package com.marketplace.report.repository;

import com.marketplace.report.model.Report;
import com.marketplace.report.model.ReportStatus;
import com.marketplace.report.model.ReportTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndTargetTypeAndProductIdAndStatus(
            Long reporterId, ReportTargetType targetType, Long productId, ReportStatus status);

    boolean existsByReporterIdAndTargetTypeAndReportedUserIdAndStatus(
            Long reporterId, ReportTargetType targetType, Long reportedUserId, ReportStatus status);

    @Query("""
            select count(r) from Report r
            where r.reportedUserId = :userId
               or r.productId in (select p.id from Product p where p.sellerId = :userId)
            """)
    long countAgainstUserAndProducts(@Param("userId") Long userId);

    @Query("""
            select r from Report r
            where (:status is null or r.status = :status)
              and (:targetType is null or r.targetType = :targetType)
            order by r.createdAt desc, r.id desc
            """)
    Page<Report> findForAdmin(
            @Param("status") ReportStatus status,
            @Param("targetType") ReportTargetType targetType,
            Pageable pageable);
}
