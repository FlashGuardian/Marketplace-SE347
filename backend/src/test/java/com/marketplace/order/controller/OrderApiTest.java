package com.marketplace.order.controller;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.JwtService;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.PurchaseRequest;
import com.marketplace.order.service.PurchaseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** UC11: xem đơn theo vai trò, chi tiết và lịch sử; kiểm tra quyền (FR-010..FR-020, SC-006). */
@SpringBootTest
@AutoConfigureMockMvc
class OrderApiTest {

    static final Timestamp T = Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 9, 0));

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;
    @Autowired PurchaseService purchaseService;

    String buyerEmail;
    String sellerAEmail;
    String sellerBEmail;
    String strangerEmail;
    String buyerToken;
    String sellerAToken;
    String sellerBToken;
    String strangerToken;

    @BeforeEach
    void setUp() {
        jdbc.execute("DROP TABLE IF EXISTS products");
        jdbc.execute("CREATE TABLE products (id BIGINT AUTO_INCREMENT PRIMARY KEY, seller_id BIGINT NOT NULL, "
                + "category_id INT NOT NULL, name VARCHAR(200) NOT NULL, description VARCHAR(2000) NOT NULL, price DECIMAL(12,0) NOT NULL, "
                + "condition_level VARCHAR(20) NOT NULL, pickup_location VARCHAR(255), status VARCHAR(20) NOT NULL, "
                + "hidden_by VARCHAR(10), violation_reason VARCHAR(500), edited_at TIMESTAMP, "
                + "created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
        String s = UUID.randomUUID().toString().substring(0, 8);
        buyerEmail = "view-buyer-" + s + "@example.com";
        sellerAEmail = "view-sellera-" + s + "@example.com";
        sellerBEmail = "view-sellerb-" + s + "@example.com";
        strangerEmail = "view-stranger-" + s + "@example.com";
        buyerToken = token(buyerEmail);
        sellerAToken = token(sellerAEmail);
        sellerBToken = token(sellerBEmail);
        strangerToken = token(strangerEmail);
    }

    @Test
    void listsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/orders/purchases")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders/seller-parts")).andExpect(status().isUnauthorized());
    }

    @Test
    void buyerTabShowsOnlyOwnPurchasesAndEmptyTabShowsEmptyItems() throws Exception {
        long sellerA = user(sellerAEmail);
        long product = product(sellerA, "Đồng hồ", 700000);
        purchaseService.createPurchase(buyerEmail, request(product), key());

        mvc.perform(get("/api/orders/purchases").header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].partCount").value(1))
                .andExpect(jsonPath("$.items[0].partStatuses[0]").value("PENDING"));

        mvc.perform(get("/api/orders/purchases").header("Authorization", "Bearer " + strangerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void sellerTabShowsOnlyOwnPartsWithOnlyTheirItems() throws Exception {
        long sellerA = user(sellerAEmail);
        long sellerB = user(sellerBEmail);
        long productA = product(sellerA, "Ghế A", 100000);
        long productB = product(sellerB, "Ghế B", 200000);
        purchaseService.createPurchase(buyerEmail, new PurchaseRequest(PurchaseRequest.PurchaseSource.CART,
                List.of(productA, productB), "Người nhận", "0900000000", "Địa chỉ", Order.DeliveryMethod.MEET, null), key());

        mvc.perform(get("/api/orders/seller-parts").header("Authorization", "Bearer " + sellerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].items.length()").value(1))
                .andExpect(jsonPath("$.items[0].items[0].productId").value(productA));
    }

    @Test
    void strangerGetsTheSameNotFoundForOtherPartsAndMissingIds() throws Exception {
        long sellerA = user(sellerAEmail);
        long product = product(sellerA, "Sách", 50000);
        long partId = partOf(purchaseService.createPurchase(buyerEmail, request(product), key()).response().id());

        String existing = mvc.perform(get("/api/orders/parts/" + partId).header("Authorization", "Bearer " + strangerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();
        String missing = mvc.perform(get("/api/orders/parts/999999999").header("Authorization", "Bearer " + strangerToken))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(existing).isEqualTo(missing);
    }

    @Test
    void sellerOfOnePartCannotOpenTheOtherPartOfTheSamePurchase() throws Exception {
        long sellerA = user(sellerAEmail);
        long sellerB = user(sellerBEmail);
        long productA = product(sellerA, "Đèn", 90000);
        long productB = product(sellerB, "Quạt", 150000);
        var purchase = purchaseService.createPurchase(buyerEmail, new PurchaseRequest(PurchaseRequest.PurchaseSource.CART,
                List.of(productA, productB), "Người nhận", "0900000000", "Địa chỉ", Order.DeliveryMethod.MEET, null), key());
        long partOfB = purchase.response().parts().stream()
                .filter(part -> part.sellerId().equals(sellerB)).findFirst().orElseThrow().id();

        mvc.perform(get("/api/orders/parts/" + partOfB).header("Authorization", "Bearer " + sellerAToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void buyerDetailReturnsAllPartsAndHistoryIsChronological() throws Exception {
        long sellerA = user(sellerAEmail);
        long product = product(sellerA, "Laptop", 9000000);
        var created = purchaseService.createPurchase(buyerEmail, request(product), key());
        long partId = partOf(created.response().id());

        mvc.perform(get("/api/orders/purchases/" + created.response().id()).header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parts.length()").value(1))
                .andExpect(jsonPath("$.totalAmount").value(9000000));

        MvcResult history = mvc.perform(get("/api/orders/parts/" + partId + "/history")
                        .header("Authorization", "Bearer " + sellerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fromStatus").doesNotExist())
                .andExpect(jsonPath("$[0].toStatus").value("PENDING"))
                .andReturn();
        org.assertj.core.api.Assertions.assertThat(history.getResponse().getContentAsString()).contains("PENDING");
    }

    private PurchaseRequest request(long productId) {
        return new PurchaseRequest(PurchaseRequest.PurchaseSource.BUY_NOW, List.of(productId),
                "Người nhận", "0900000000", "Địa chỉ", Order.DeliveryMethod.MEET, null);
    }

    private String key() {
        return "view-key-" + UUID.randomUUID();
    }

    private long partOf(Long purchaseId) {
        return jdbc.queryForObject("SELECT id FROM orders WHERE purchase_id = ? ORDER BY id LIMIT 1", Long.class, purchaseId);
    }

    private String token(String email) {
        String prefix = email.substring(0, email.indexOf('@'));
        jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, 'x', ?, ?, 'USER', 'ACTIVE')",
                email, prefix, String.format("08%08d", System.nanoTime() % 100000000L));
        User user = users.findByEmail(email).orElseThrow();
        return jwt.generateAccessToken(user);
    }

    private long user(String email) {
        return users.findByEmail(email).orElseThrow().getId();
    }

    private long product(long seller, String name, int price) {
        jdbc.update("INSERT INTO products (seller_id, category_id, name, description, price, condition_level, pickup_location, status, hidden_by, created_at, updated_at) "
                + "VALUES (?, 1, ?, 'Mô tả', ?, 'GOOD', 'KTX A', 'SELLING', NULL, ?, ?)", seller, name, price, T, T);
        return jdbc.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }
}
