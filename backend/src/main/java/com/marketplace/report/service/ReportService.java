package com.marketplace.report.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.product.model.Product;
import com.marketplace.product.repository.ProductRepository;
import com.marketplace.report.dto.CreateReportRequest;
import com.marketplace.report.dto.CreateReportResponse;
import com.marketplace.report.model.Report;
import com.marketplace.report.model.ReportStatus;
import com.marketplace.report.model.ReportTargetType;
import com.marketplace.report.repository.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC17 Báo cáo vi phạm: người dùng báo cáo một sản phẩm hoặc một người dùng; Admin xử lý ở UC21. */
@Service
public class ReportService {

    private final ReportRepository reports;
    private final ProductRepository products;
    private final UserRepository users;

    public ReportService(ReportRepository reports, ProductRepository products, UserRepository users) {
        this.reports = reports;
        this.products = products;
        this.users = users;
    }

    @Transactional
    public CreateReportResponse create(String reporterEmail, CreateReportRequest request) {
        Long reporterId = users.findByEmail(reporterEmail).map(User::getId).orElseThrow();
        String description = request.description() == null ? "" : request.description().trim();

        Report report;
        if (request.targetType() == ReportTargetType.PRODUCT) {
            if (request.productId() == null || request.reportedUserId() != null) {
                throw ReportException.validation("Báo cáo sản phẩm cần productId và không kèm reportedUserId.");
            }
            Product product = products.findById(request.productId()).orElseThrow(ReportException::productNotFound);
            if (reporterId.equals(product.getSellerId())) {
                throw ReportException.selfReport();
            }
            if (reports.existsByReporterIdAndTargetTypeAndProductIdAndStatus(
                    reporterId, ReportTargetType.PRODUCT, product.getId(), ReportStatus.PENDING)) {
                throw ReportException.duplicatePending();
            }
            report = Report.ofProduct(reporterId, product.getId(), request.reason(), description);
        } else {
            if (request.reportedUserId() == null || request.productId() != null) {
                throw ReportException.validation("Báo cáo người dùng cần reportedUserId và không kèm productId.");
            }
            User reported = users.findById(request.reportedUserId()).orElseThrow(ReportException::userNotFound);
            if (reporterId.equals(reported.getId())) {
                throw ReportException.selfReport();
            }
            if (reports.existsByReporterIdAndTargetTypeAndReportedUserIdAndStatus(
                    reporterId, ReportTargetType.USER, reported.getId(), ReportStatus.PENDING)) {
                throw ReportException.duplicatePending();
            }
            report = Report.ofUser(reporterId, reported.getId(), request.reason(), description);
        }
        Report saved = reports.save(report);
        return new CreateReportResponse(saved.getId(), saved.getStatus().name());
    }
}
