package com.marketplace.order.service;

import com.marketplace.order.model.Order;
import com.marketplace.order.model.PurchaseRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** FR-007, SC-002: two buyers race for the last single-unit product; only one purchase may succeed. */
@Tag("mysql")
@SpringBootTest
class PurchaseConcurrencyTest {

    static final Timestamp T = Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 9, 0));

    @Autowired PurchaseService purchaseService;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setUpProductsTable() {
        jdbc.execute("DROP TABLE IF EXISTS products");
        jdbc.execute("CREATE TABLE products (id BIGINT AUTO_INCREMENT PRIMARY KEY, seller_id BIGINT NOT NULL, "
                + "category_id INT NOT NULL, name VARCHAR(200) NOT NULL, description VARCHAR(2000) NOT NULL, price DECIMAL(12,0) NOT NULL, "
                + "condition_level VARCHAR(20) NOT NULL, pickup_location VARCHAR(255), status VARCHAR(20) NOT NULL, "
                + "hidden_by VARCHAR(10), violation_reason VARCHAR(500), edited_at TIMESTAMP, "
                + "created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
    }

    @Test
    void onlyOneOfTwoConcurrentBuyersCanConfirmTheSameProduct() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String buyerA = user("race-a-" + s);
        String buyerB = user("race-b-" + s);
        String sellerEmail = user("race-seller-" + s);
        long seller = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, sellerEmail);
        jdbc.update("INSERT INTO products (seller_id, category_id, name, description, price, condition_level, pickup_location, status, hidden_by, created_at, updated_at) "
                + "VALUES (?, 1, 'Đồ cuối', 'Mô tả', 100000, 'GOOD', 'KTX A', 'SELLING', NULL, ?, ?)", seller, T, T);
        long product = jdbc.queryForObject("SELECT MAX(id) FROM products", Long.class);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<String> first = pool.submit(attempt(start, buyerA, product));
            Future<String> second = pool.submit(attempt(start, buyerB, product));
            start.countDown();
            List<String> outcomes = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));

            assertThat(outcomes).containsOnlyOnce("CREATED");
            assertThat(outcomes).containsOnlyOnce("PRODUCTS_UNAVAILABLE");
        } finally {
            pool.shutdownNow();
        }
    }

    private Callable<String> attempt(CountDownLatch start, String email, long product) {
        return () -> {
            start.await();
            try {
                purchaseService.createPurchase(email, new PurchaseRequest(PurchaseRequest.PurchaseSource.BUY_NOW,
                        List.of(product), "Người nhận", "0900000000", "Địa chỉ", Order.DeliveryMethod.MEET, null),
                        "race-key-" + UUID.randomUUID());
                return "CREATED";
            } catch (PurchaseException exception) {
                return exception.getCode();
            }
        };
    }

    private String user(String prefix) {
        String email = prefix + "@example.com";
        jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, 'x', ?, ?, 'USER', 'ACTIVE')",
                email, prefix, String.format("06%08d", System.nanoTime() % 100000000L));
        return email;
    }
}
