package com.marketplace.report.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Báo cáo vi phạm (bảng reports). UC17 tạo báo cáo ở trạng thái PENDING; Admin xử lý ở UC21 (các cột
 * result, actionTaken, handledBy, handlerNote, handledAt dành cho bước đó).
 */
@Entity
@Table(name = "reports")
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false)
    private ReportTargetType targetType;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "reported_user_id")
    private Long reportedUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false)
    private ReportReason reason;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReportStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "result")
    private ReportResult result;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_taken")
    private ReportAction actionTaken;

    @Column(name = "handled_by")
    private Long handledBy;

    @Column(name = "handler_note", length = 1000)
    private String handlerNote;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Report() {
    }

    private Report(Long reporterId, ReportTargetType targetType, Long productId, Long reportedUserId,
                   ReportReason reason, String description) {
        this.reporterId = reporterId;
        this.targetType = targetType;
        this.productId = productId;
        this.reportedUserId = reportedUserId;
        this.reason = reason;
        this.description = description;
        this.status = ReportStatus.PENDING;
    }

    public static Report ofProduct(Long reporterId, Long productId, ReportReason reason, String description) {
        return new Report(reporterId, ReportTargetType.PRODUCT, productId, null, reason, description);
    }

    public static Report ofUser(Long reporterId, Long reportedUserId, ReportReason reason, String description) {
        return new Report(reporterId, ReportTargetType.USER, null, reportedUserId, reason, description);
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getReporterId() {
        return reporterId;
    }

    public ReportTargetType getTargetType() {
        return targetType;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getReportedUserId() {
        return reportedUserId;
    }

    public ReportReason getReason() {
        return reason;
    }

    public String getDescription() {
        return description;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public ReportResult getResult() {
        return result;
    }

    public ReportAction getActionTaken() {
        return actionTaken;
    }

    public Long getHandledBy() {
        return handledBy;
    }

    public String getHandlerNote() {
        return handlerNote;
    }

    public LocalDateTime getHandledAt() {
        return handledAt;
    }

    /** UC21: Admin ghi kết quả xử lý, chuyển báo cáo sang RESOLVED. */
    public void resolve(Long adminId, ReportResult result, ReportAction action, String note) {
        this.status = ReportStatus.RESOLVED;
        this.result = result;
        this.actionTaken = action;
        this.handledBy = adminId;
        this.handlerNote = note;
        this.handledAt = LocalDateTime.now();
    }
}
