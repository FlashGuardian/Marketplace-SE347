package com.marketplace.review;

import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.JwtService;
import com.marketplace.order.model.Order;
import com.marketplace.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** UC16 Đánh giá giao dịch qua HTTP: gửi đánh giá, xem đánh giá của mình, xem đánh giá của một người. */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtService jwt;
    @Autowired OrderRepository orders;

    long buyer;
    long seller;
    long outsider;
    String buyerToken;
    String sellerToken;
    String outsiderToken;
    int orderCounter;

    @BeforeEach
    void setUp() {
        // Bảng reviews và hai cột điểm trung bình của users chưa có entity, nên test tự bảo đảm chúng tồn tại.
        jdbc.execute("CREATE TABLE IF NOT EXISTS reviews (id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, "
                + "reviewer_id BIGINT NOT NULL, reviewee_id BIGINT NOT NULL, rating TINYINT NOT NULL, comment VARCHAR(500), "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL, CONSTRAINT uq_rv_once UNIQUE (order_id, reviewer_id))");
        jdbc.execute("ALTER TABLE users ADD COLUMN IF NOT EXISTS rating_avg DECIMAL(3,2) DEFAULT 0 NOT NULL");
        jdbc.execute("ALTER TABLE users ADD COLUMN IF NOT EXISTS rating_count INT DEFAULT 0 NOT NULL");
        jdbc.update("DELETE FROM reviews");
        buyer = user("rv.buyer@example.com", "0966000001", "Người mua A");
        seller = user("rv.seller@example.com", "0966000002", "Người bán B");
        outsider = user("rv.outsider@example.com", "0966000003", "Người ngoài C");
        jdbc.update("UPDATE users SET rating_avg = 0, rating_count = 0 WHERE id IN (?, ?, ?)", buyer, seller, outsider);
        buyerToken = token("rv.buyer@example.com");
        sellerToken = token("rv.seller@example.com");
        outsiderToken = token("rv.outsider@example.com");
    }

    long user(String email, String phone, String fullName) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        if (exists == null || exists == 0) {
            jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, ?, ?, ?, 'USER', 'ACTIVE')",
                    email, passwordEncoder.encode("12345678"), fullName, phone);
        }
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    String token(String email) {
        return jwt.generateAccessToken(users.findByEmail(email).orElseThrow());
    }

    /** Một đơn buyer mua của seller, ở trạng thái đã cho; completedDaysAgo chỉ dùng khi đơn đã hoàn thành. */
    long order(String status, int completedDaysAgo) {
        Order saved = orders.save(new Order("RV" + (++orderCounter) + (System.nanoTime() % 1000000L), buyer, seller, "Người nhận",
                "0900000000", "Địa chỉ", Order.DeliveryMethod.MEET, BigDecimal.TEN, LocalDateTime.now().plusDays(2)));
        Timestamp completedAt = "COMPLETED".equals(status)
                ? Timestamp.valueOf(LocalDateTime.now().minusDays(completedDaysAgo)) : null;
        jdbc.update("UPDATE orders SET status = ?, completed_at = ? WHERE id = ?", status, completedAt, saved.getId());
        return saved.getId();
    }

    long completed() {
        return order("COMPLETED", 1);
    }

    MockHttpServletRequestBuilder review(String token, long orderId, String body) {
        return post("/api/orders/" + orderId + "/reviews").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    BigDecimal ratingAvgOf(long userId) {
        return jdbc.queryForObject("SELECT rating_avg FROM users WHERE id = ?", BigDecimal.class, userId);
    }

    int ratingCountOf(long userId) {
        return jdbc.queryForObject("SELECT rating_count FROM users WHERE id = ?", Integer.class, userId);
    }

    // ===== Đăng nhập =====

    @Test
    void sendingAndViewingMyReviewNeedALoginButTheListIsPublic() throws Exception {
        long orderId = completed();
        mvc.perform(post("/api/orders/" + orderId + "/reviews").contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/orders/" + orderId + "/reviews/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/" + seller + "/reviews")).andExpect(status().isOk());
    }

    // ===== UC16.1 Gửi đánh giá =====

    @Test
    void theBuyerReviewsTheSellerAndTheSellersRatingIsUpdated() throws Exception {
        long orderId = completed();

        mvc.perform(review(buyerToken, orderId, "{\"rating\":5,\"comment\":\"  Người bán nhiệt tình  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());

        var row = jdbc.queryForMap("SELECT reviewer_id, reviewee_id, rating, comment FROM reviews WHERE order_id = ?", orderId);
        assertThat(((Number) row.get("REVIEWER_ID")).longValue()).isEqualTo(buyer);
        assertThat(((Number) row.get("REVIEWEE_ID")).longValue()).isEqualTo(seller);
        assertThat(((Number) row.get("RATING")).intValue()).isEqualTo(5);
        assertThat(row.get("COMMENT")).isEqualTo("Người bán nhiệt tình");
        assertThat(ratingAvgOf(seller)).isEqualByComparingTo("5.00");
        assertThat(ratingCountOf(seller)).isEqualTo(1);
        assertThat(ratingCountOf(buyer)).isZero();
    }

    @Test
    void theSellerMayReviewTheBuyerOfTheSameOrderToo() throws Exception {
        long orderId = completed();
        mvc.perform(review(buyerToken, orderId, "{\"rating\":5}")).andExpect(status().isCreated());

        mvc.perform(review(sellerToken, orderId, "{\"rating\":4,\"comment\":\"Giao dịch nhanh gọn\"}"))
                .andExpect(status().isCreated());

        assertThat(ratingAvgOf(buyer)).isEqualByComparingTo("4.00");
        assertThat(ratingCountOf(buyer)).isEqualTo(1);
        assertThat(ratingAvgOf(seller)).isEqualByComparingTo("5.00");
    }

    @Test
    void theAverageCoversEveryReviewTheUserReceived() throws Exception {
        mvc.perform(review(buyerToken, completed(), "{\"rating\":5}")).andExpect(status().isCreated());
        mvc.perform(review(buyerToken, completed(), "{\"rating\":4}")).andExpect(status().isCreated());

        assertThat(ratingAvgOf(seller)).isEqualByComparingTo("4.50");
        assertThat(ratingCountOf(seller)).isEqualTo(2);
    }

    @Test
    void aSecondReviewOfTheSameOrderBySamePersonIsRejected() throws Exception {
        long orderId = completed();
        mvc.perform(review(buyerToken, orderId, "{\"rating\":5}")).andExpect(status().isCreated());

        mvc.perform(review(buyerToken, orderId, "{\"rating\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_REVIEWED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviews", Integer.class)).isEqualTo(1);
        assertThat(ratingAvgOf(seller)).isEqualByComparingTo("5.00");
    }

    @Test
    void onlyTheTwoPartiesOfTheOrderMayReviewIt() throws Exception {
        long orderId = completed();

        mvc.perform(review(outsiderToken, orderId, "{\"rating\":5}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ORDER_PARTY"));
        mvc.perform(review(buyerToken, 999999, "{\"rating\":5}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviews", Integer.class)).isZero();
    }

    @Test
    void anOrderThatIsNotCompletedCannotBeReviewed() throws Exception {
        for (String state : new String[]{"PENDING", "CONFIRMED", "SHIPPING", "REJECTED", "CANCELLED"}) {
            mvc.perform(review(buyerToken, order(state, 0), "{\"rating\":5}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ORDER_NOT_COMPLETED"));
        }
    }

    @Test
    void theReviewWindowIsSevenDaysAfterCompletion() throws Exception {
        mvc.perform(review(buyerToken, order("COMPLETED", 6), "{\"rating\":5}")).andExpect(status().isCreated());
        mvc.perform(review(buyerToken, order("COMPLETED", 8), "{\"rating\":5}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_EXPIRED"));
    }

    @Test
    void theRatingMustBeAWholeNumberFromOneToFive() throws Exception {
        long orderId = completed();
        for (String body : new String[]{"{}", "{\"rating\":null}", "{\"rating\":0}", "{\"rating\":6}", "{\"rating\":-1}",
                "{\"rating\":4.5}", "{\"rating\":\"năm\"}", "{khong phai json"}) {
            mvc.perform(review(buyerToken, orderId, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("RATING_REQUIRED"));
        }
        mvc.perform(review(buyerToken, orderId, "{\"rating\":5.0}")).andExpect(status().isCreated());
    }

    @Test
    void theCommentIsOptionalButLimitedTo500Characters() throws Exception {
        long first = completed();
        mvc.perform(review(buyerToken, first, "{\"rating\":3,\"comment\":\"   \"}")).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT comment FROM reviews WHERE order_id = ?", String.class, first)).isNull();

        long second = completed();
        mvc.perform(review(buyerToken, second, "{\"rating\":3,\"comment\":\"" + "n".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMENT_TOO_LONG"));
        mvc.perform(review(buyerToken, second, "{\"rating\":3,\"comment\":\"" + "n".repeat(500) + "\"}"))
                .andExpect(status().isCreated());
    }

    // ===== UC16.2 Đánh giá của tôi =====

    @Test
    void myReviewIsNotFoundUntilISendOneThenItIsShown() throws Exception {
        long orderId = completed();
        mvc.perform(get("/api/orders/" + orderId + "/reviews/mine").header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_REVIEWED"));

        mvc.perform(review(buyerToken, orderId, "{\"rating\":4,\"comment\":\"Ổn\"}")).andExpect(status().isCreated());

        mvc.perform(get("/api/orders/" + orderId + "/reviews/mine").header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.comment").value("Ổn"))
                .andExpect(jsonPath("$.createdAt").exists());
        mvc.perform(get("/api/orders/" + orderId + "/reviews/mine").header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + orderId + "/reviews/mine").header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_ORDER_PARTY"));
    }

    // ===== UC16.3 Đánh giá của một người =====

    @Test
    void aPersonsReviewsArePublicNewestFirstWithTheReviewerAndTheAverage() throws Exception {
        long older = completed();
        mvc.perform(review(buyerToken, older, "{\"rating\":5,\"comment\":\"Cũ hơn\"}")).andExpect(status().isCreated());
        jdbc.update("UPDATE reviews SET created_at = ? WHERE order_id = ?", Timestamp.valueOf(LocalDateTime.now().minusDays(2)), older);
        mvc.perform(review(buyerToken, completed(), "{\"rating\":4,\"comment\":\"Mới hơn\"}")).andExpect(status().isCreated());

        mvc.perform(get("/api/users/" + seller + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[*].comment", contains("Mới hơn", "Cũ hơn")))
                .andExpect(jsonPath("$.items[0].rating").value(4))
                .andExpect(jsonPath("$.items[0].reviewer.id").value(buyer))
                .andExpect(jsonPath("$.items[0].reviewer.fullName").value("Người mua A"))
                .andExpect(jsonPath("$.items[0].createdAt").exists())
                .andExpect(jsonPath("$.ratingAvg").value(4.5))
                .andExpect(jsonPath("$.ratingCount").value(2))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void aPersonWithoutReviewsHasAnEmptyListAndAZeroAverage() throws Exception {
        mvc.perform(get("/api/users/" + outsider + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.ratingAvg").value(0.0))
                .andExpect(jsonPath("$.ratingCount").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void theListIsPaginatedAndRejectsBadParametersAndUnknownUsers() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(review(buyerToken, completed(), "{\"rating\":5}")).andExpect(status().isCreated());
        }

        mvc.perform(get("/api/users/" + seller + "/reviews").param("size", "2").param("page", "3"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));
        for (String[] bad : new String[][]{{"page", "0"}, {"size", "0"}, {"size", "51"}}) {
            mvc.perform(get("/api/users/" + seller + "/reviews").param(bad[0], bad[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_PAGINATION"));
        }
        mvc.perform(get("/api/users/999999/reviews"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        mvc.perform(get("/api/users/abc/reviews"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}
