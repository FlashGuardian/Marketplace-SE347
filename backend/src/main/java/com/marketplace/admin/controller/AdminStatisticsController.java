package com.marketplace.admin.controller;

import com.marketplace.admin.dto.AdminStatisticsResponse;
import com.marketplace.admin.dto.AdminStatisticsResponse.Orders;
import com.marketplace.admin.dto.AdminStatisticsResponse.Products;
import com.marketplace.admin.dto.AdminStatisticsResponse.Reports;
import com.marketplace.admin.dto.AdminStatisticsResponse.Users;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC22: thống kê quản trị (thẻ số liệu). /api/admin/** đã được SecurityConfig giới hạn cho ADMIN. */
@RestController
@RequestMapping("/api/admin/statistics")
public class AdminStatisticsController {

    private final JdbcClient jdbc;

    public AdminStatisticsController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public ResponseEntity<AdminStatisticsResponse> statistics() {
        Users users = new Users(
                count("SELECT COUNT(*) FROM users"),
                count("SELECT COUNT(*) FROM users WHERE status = 'ACTIVE'"),
                count("SELECT COUNT(*) FROM users WHERE status = 'LOCKED'"));
        Products products = new Products(
                count("SELECT COUNT(*) FROM products"),
                count("SELECT COUNT(*) FROM products WHERE status = 'SELLING'"),
                count("SELECT COUNT(*) FROM products WHERE status = 'HELD'"),
                count("SELECT COUNT(*) FROM products WHERE status = 'SOLD'"),
                count("SELECT COUNT(*) FROM products WHERE status = 'HIDDEN'"),
                count("SELECT COUNT(*) FROM products WHERE status = 'REMOVED'"));
        Orders orders = new Orders(
                count("SELECT COUNT(*) FROM orders"),
                count("SELECT COUNT(*) FROM orders WHERE status = 'PENDING'"),
                count("SELECT COUNT(*) FROM orders WHERE status = 'CONFIRMED'"),
                count("SELECT COUNT(*) FROM orders WHERE status = 'SHIPPING'"),
                count("SELECT COUNT(*) FROM orders WHERE status = 'COMPLETED'"),
                count("SELECT COUNT(*) FROM orders WHERE status = 'REJECTED'"),
                count("SELECT COUNT(*) FROM orders WHERE status = 'CANCELLED'"),
                count("SELECT COALESCE(SUM(total_amount), 0) FROM orders WHERE status = 'COMPLETED'"));
        Reports reports = new Reports(
                count("SELECT COUNT(*) FROM reports"),
                count("SELECT COUNT(*) FROM reports WHERE status = 'PENDING'"),
                count("SELECT COUNT(*) FROM reports WHERE status = 'RESOLVED'"));
        return ResponseEntity.ok(new AdminStatisticsResponse(users, products, orders, reports));
    }

    private long count(String sql) {
        Long value = jdbc.sql(sql).query(Long.class).single();
        return value == null ? 0L : value;
    }
}
