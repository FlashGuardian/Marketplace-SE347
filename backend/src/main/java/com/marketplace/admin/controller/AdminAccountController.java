package com.marketplace.admin.controller;

import com.marketplace.admin.dto.AdminAccountDetailsResponse;
import com.marketplace.admin.dto.AdminAccountPage;
import com.marketplace.admin.dto.LockAccountRequest;
import com.marketplace.admin.service.AdminAccountService;
import com.marketplace.auth.model.User;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/accounts")
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    public AdminAccountController(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @GetMapping
    public ResponseEntity<AdminAccountPage> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) User.Status status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(adminAccountService.list(page, size, query, status));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminAccountDetailsResponse> getDetails(@PathVariable Long userId) {
        return ResponseEntity.ok(adminAccountService.getDetails(userId));
    }

    @PatchMapping("/{userId}/lock")
    public ResponseEntity<Void> lock(
            @PathVariable Long userId,
            @Valid @RequestBody LockAccountRequest request,
            Authentication authentication
    ) {
        adminAccountService.lockAccount(userId, request.lockReason(), authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{userId}/unlock")
    public ResponseEntity<Void> unlock(@PathVariable Long userId, Authentication authentication) {
        adminAccountService.unlockAccount(userId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
