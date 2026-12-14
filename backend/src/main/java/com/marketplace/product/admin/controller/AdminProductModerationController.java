package com.marketplace.product.admin.controller;

import com.marketplace.product.admin.dto.AdminProductItem;
import com.marketplace.product.admin.dto.ModerationRequest;
import com.marketplace.product.admin.service.AdminProductModerationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/products")
public class AdminProductModerationController {
    private final AdminProductModerationService service;
    public AdminProductModerationController(AdminProductModerationService service) { this.service = service; }
    @GetMapping public ResponseEntity<List<AdminProductItem>> list(@RequestParam(required=false) String status, @RequestParam(required=false) String keyword) {
        return ResponseEntity.ok(service.list(status, keyword));
    }
    @PostMapping("/{id}/hide") public ResponseEntity<Void> hide(@PathVariable long id, @Valid @RequestBody ModerationRequest request) {
        service.hide(id, request.reason()); return ResponseEntity.noContent().build();
    }
    @PostMapping("/{id}/remove") public ResponseEntity<Void> remove(@PathVariable long id, @Valid @RequestBody ModerationRequest request) {
        service.remove(id, request.reason()); return ResponseEntity.noContent().build();
    }
}
