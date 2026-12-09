package com.marketplace.order.controller;

import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP contract of POST /api/orders/purchases (contracts/orders-api.md, section 1). */
@SpringBootTest
@AutoConfigureMockMvc
class PurchaseApiTest {

    static final Timestamp T = Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 9, 0));

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;

    String buyerToken;
    long sellerId;

    @BeforeEach
    void setUp() {
        jdbc.execute("DROP TABLE IF EXISTS products");
        jdbc.execute("CREATE TABLE products (id BIGINT AUTO_INCREMENT PRIMARY KEY, seller_id BIGINT NOT NULL, "
                + "category_id INT NOT NULL, name VARCHAR(200) NOT NULL, description VARCHAR(2000) NOT NULL, price DECIMAL(12,0) NOT NULL, "
                + "condition_level VARCHAR(20) NOT NULL, pickup_location VARCHAR(255), status VARCHAR(20) NOT NULL, "
                + "hidden_by VARCHAR(10), violation_reason VARCHAR(500), edited_at TIMESTAMP, "
                + "created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String buyerEmail = "api-buyer-" + suffix + "@example.com";
        jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, 'x', 'Người mua', ?, 'USER', 'ACTIVE')",
                buyerEmail, "08" + suffix.replaceAll("[^0-9]", "00000000").substring(0, 8));
        buyerToken = jwt.generateAccessToken(users.findByEmail(buyerEmail).orElseThrow());
        sellerId = seller("api-seller-" + suffix);
    }

    @Test
    void unauthenticatedPurchaseIsRejected() throws Exception {
        mvc.perform(post("/api/orders/purchases")
                        .header("Idempotency-Key", "api-key-0001")
                        .contentType("application/json")
                        .content(body("CART", 1)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsPreflightAllowsIdempotencyKey() throws Exception {
        mvc.perform(options("/api/orders/purchases")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("Access-Control-Allow-Headers",
                                org.hamcrest.Matchers.containsStringIgnoringCase("Idempotency-Key")));
    }

    @Test
    void validPurchaseReturns201AndReplayReturns200() throws Exception {
        long product = product("Máy ảnh cũ", 900000, "SELLING");
        String key = "api-key-" + UUID.randomUUID();

        mvc.perform(post("/api/orders/purchases")
                        .header("Authorization", "Bearer " + buyerToken)
                        .header("Idempotency-Key", key)
                        .contentType("application/json")
                        .content(body("BUY_NOW", product)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.purchaseCode").exists())
                .andExpect(jsonPath("$.parts[0].items[0].productId").value(product));

        mvc.perform(post("/api/orders/purchases")
                        .header("Authorization", "Bearer " + buyerToken)
                        .header("Idempotency-Key", key)
                        .contentType("application/json")
                        .content(body("BUY_NOW", product)))
                .andExpect(status().isOk());
    }

    @Test
    void buyNowWithMoreThanOneProductIsValidationError() throws Exception {
        long first = product("Sách 1", 10000, "SELLING");
        long second = product("Sách 2", 20000, "SELLING");

        mvc.perform(post("/api/orders/purchases")
                        .header("Authorization", "Bearer " + buyerToken)
                        .header("Idempotency-Key", "api-key-" + UUID.randomUUID())
                        .contentType("application/json")
                        .content("{\"source\":\"BUY_NOW\",\"productIds\":[" + first + "," + second + "],"
                                + "\"receiverName\":\"A\",\"receiverPhone\":\"0900000000\","
                                + "\"receiverAddress\":\"Địa chỉ\",\"deliveryMethod\":\"MEET\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void unavailableProductReturns409WithProductIds() throws Exception {
        long hidden = product("Ẩn", 10000, "HIDDEN");

        mvc.perform(post("/api/orders/purchases")
                        .header("Authorization", "Bearer " + buyerToken)
                        .header("Idempotency-Key", "api-key-" + UUID.randomUUID())
                        .contentType("application/json")
                        .content(body("BUY_NOW", hidden)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCTS_UNAVAILABLE"))
                .andExpect(jsonPath("$.productIds[0]").value(hidden));
    }

    @Test
    void missingIdempotencyKeyIsValidationError() throws Exception {
        long product = product("Không khóa", 10000, "SELLING");

        mvc.perform(post("/api/orders/purchases")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType("application/json")
                        .content(body("BUY_NOW", product)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private String body(String source, long... productIds) {
        StringBuilder ids = new StringBuilder();
        for (long id : productIds) {
            if (ids.length() > 0) ids.append(',');
            ids.append(id);
        }
        return "{\"source\":\"" + source + "\",\"productIds\":[" + ids + "],"
                + "\"receiverName\":\"Người nhận\",\"receiverPhone\":\"0900000000\","
                + "\"receiverAddress\":\"Địa chỉ nhận\",\"deliveryMethod\":\"MEET\"}";
    }

    private long seller(String prefix) {
        String email = prefix + "@example.com";
        jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, 'x', ?, ?, 'USER', 'ACTIVE')",
                email, prefix, "07" + prefix.replaceAll("[^0-9]", "00000000").substring(0, 8));
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private long product(String name, int price, String status) {
        jdbc.update("INSERT INTO products (seller_id, category_id, name, description, price, condition_level, pickup_location, status, hidden_by, created_at, updated_at) "
                + "VALUES (?, 1, ?, 'Mô tả', ?, 'GOOD', 'KTX A', ?, NULL, ?, ?)", sellerId, name, price, status, T, T);
        return jdbc.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }
}
