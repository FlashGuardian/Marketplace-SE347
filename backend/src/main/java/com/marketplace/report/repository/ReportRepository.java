package com.marketplace.report.repository;

import com.marketplace.report.model.Report;
import com.marketplace.report.model.ReportStatus;
import com.marketplace.report.model.ReportTargetType;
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
}
