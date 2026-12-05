package com.marketplace.report.controller;

import com.marketplace.report.dto.CreateReportRequest;
import com.marketplace.report.dto.CreateReportResponse;
import com.marketplace.report.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC17.1 Gửi báo cáo vi phạm. Cần đăng nhập. */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    public ResponseEntity<CreateReportResponse> create(
            Authentication authentication,
            @Valid @RequestBody CreateReportRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reportService.create(authentication.getName(), request));
    }
}
