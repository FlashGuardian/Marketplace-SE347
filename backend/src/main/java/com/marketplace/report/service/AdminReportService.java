package com.marketplace.report.service;

import com.marketplace.admin.service.AdminAccountLockNotAllowedException;
import com.marketplace.admin.service.AdminAccountService;
import com.marketplace.audit.model.AuditLog;
import com.marketplace.audit.service.AuditLogService;
import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.notification.model.NotificationRefType;
import com.marketplace.notification.model.NotificationType;
import com.marketplace.notification.service.NotificationService;
import com.marketplace.product.model.Product;
import com.marketplace.product.repository.ProductRepository;
import com.marketplace.report.dto.AdminReportPage;
import com.marketplace.report.dto.AdminReportResponse;
import com.marketplace.report.dto.HandleReportRequest;
import com.marketplace.report.model.Report;
import com.marketplace.report.model.ReportAction;
import com.marketplace.report.model.ReportResult;
import com.marketplace.report.model.ReportStatus;
import com.marketplace.report.model.ReportTargetType;
import com.marketplace.report.repository.ReportRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC21 Xử lý báo cáo vi phạm (Admin): xem danh sách, xem chi tiết, ghi kết quả xử lý. */
@Service
public class AdminReportService {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    private final ReportRepository reports;
    private final UserRepository users;
    private final ProductRepository products;
    private final AdminAccountService accounts;
    private final AuditLogService auditLog;
    private final NotificationService notifications;

    public AdminReportService(ReportRepository reports, UserRepository users, ProductRepository products,
                              AdminAccountService accounts, AuditLogService auditLog,
                              NotificationService notifications) {
        this.reports = reports;
        this.users = users;
        this.products = products;
        this.accounts = accounts;
        this.auditLog = auditLog;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public AdminReportPage list(ReportStatus status, ReportTargetType targetType, Integer page, Integer size) {
        int pageNumber = page == null ? 1 : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 1 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw ReportException.validation("page phải từ 1 và size từ 1 đến " + MAX_SIZE + ".");
        }
        Page<Report> result = reports.findForAdmin(status, targetType, PageRequest.of(pageNumber - 1, pageSize));
        return new AdminReportPage(result.getContent().stream().map(this::toResponse).toList(),
                pageNumber, pageSize, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public AdminReportResponse get(Long id) {
        return toResponse(reports.findById(id).orElseThrow(ReportException::reportNotFound));
    }

    @Transactional
    public AdminReportResponse handle(Long id, HandleReportRequest request, String adminEmail) {
        Report report = reports.findById(id).orElseThrow(ReportException::reportNotFound);
        if (report.getStatus() == ReportStatus.RESOLVED) {
            throw ReportException.alreadyHandled();
        }
        ReportAction action = request.actionTaken() == null ? ReportAction.NONE : request.actionTaken();
        if (action == ReportAction.REMOVE_PRODUCT) {
            throw ReportException.validation("Gỡ sản phẩm thực hiện ở màn hình Kiểm duyệt sản phẩm (UC20).");
        }
        if (request.result() == ReportResult.REJECTED && action != ReportAction.NONE) {
            throw ReportException.validation("Báo cáo bị bác bỏ thì không kèm hành động xử lý.");
        }
        Long adminId = users.findByEmail(adminEmail).map(User::getId).orElseThrow();
        String note = request.handlerNote().trim();

        if (action == ReportAction.LOCK_ACCOUNT) {
            try {
                accounts.lockAccount(violatingUserId(report), "Báo cáo vi phạm #" + id + ": " + note, adminEmail);
            } catch (AdminAccountLockNotAllowedException e) {
                throw ReportException.validation("Không thể khóa tài khoản quản trị viên hoặc chính bạn.");
            }
        }
        report.resolve(adminId, request.result(), action, note);
        reports.save(report);
        auditLog.record(adminId, "HANDLE_REPORT", AuditLog.TargetType.REPORT, id, note);
        notifications.notify(report.getReporterId(), NotificationType.REPORT_RESOLVED,
                "Báo cáo #" + id + " của bạn đã được xử lý. Kết quả: "
                        + (request.result() == ReportResult.VALID ? "báo cáo hợp lệ." : "báo cáo không được chấp nhận."),
                NotificationRefType.REPORT, id);
        return toResponse(report);
    }

    /** Người bị khóa: chính người bị báo cáo, hoặc người bán của sản phẩm bị báo cáo. */
    private Long violatingUserId(Report report) {
        if (report.getTargetType() == ReportTargetType.USER) {
            return report.getReportedUserId();
        }
        return products.findById(report.getProductId()).map(Product::getSellerId)
                .orElseThrow(ReportException::productNotFound);
    }

    private AdminReportResponse toResponse(Report r) {
        String productName = r.getProductId() == null ? null
                : products.findById(r.getProductId()).map(Product::getName).orElse(null);
        return new AdminReportResponse(r.getId(), r.getTargetType(), r.getReason(), r.getDescription(),
                r.getStatus(), r.getCreatedAt(), r.getReporterId(), userName(r.getReporterId()),
                r.getProductId(), productName, r.getReportedUserId(), userName(r.getReportedUserId()),
                r.getResult(), r.getActionTaken(), r.getHandlerNote(), r.getHandledAt());
    }

    private String userName(Long id) {
        return id == null ? null : users.findById(id).map(User::getFullName).orElse(null);
    }
}
