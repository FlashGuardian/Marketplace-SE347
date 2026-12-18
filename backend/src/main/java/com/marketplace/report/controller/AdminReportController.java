package com.marketplace.report.controller;

import com.marketplace.report.dto.AdminReportPage;
import com.marketplace.report.dto.AdminReportResponse;
import com.marketplace.report.dto.HandleReportRequest;
import com.marketplace.report.model.ReportStatus;
import com.marketplace.report.model.ReportTargetType;
import com.marketplace.report.service.AdminReportService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** UC21 Admin xử lý báo cáo vi phạm. /api/admin/** đã yêu cầu role ADMIN trong SecurityConfig. */
@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController {

    private final AdminReportService service;

    public AdminReportController(AdminReportService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<AdminReportPage> list(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) ReportTargetType targetType,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(service.list(status, targetType, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminReportResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PatchMapping("/{id}/handle")
    public ResponseEntity<AdminReportResponse> handle(
            @PathVariable Long id, @Valid @RequestBody HandleReportRequest request, Authentication authentication) {
        return ResponseEntity.ok(service.handle(id, request, authentication.getName()));
    }
}
