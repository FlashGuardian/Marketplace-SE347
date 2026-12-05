package com.marketplace.report;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.JwtService;
import com.marketplace.report.model.Report;
import com.marketplace.report.model.ReportReason;
import com.marketplace.report.model.ReportStatus;
import com.marketplace.report.model.ReportTargetType;
import com.marketplace.report.repository.ReportRepository;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** UC17.1 Gửi báo cáo vi phạm qua HTTP: báo cáo sản phẩm hoặc người dùng, các lỗi nghiệp vụ và dữ liệu sai. */
@SpringBootTest
@AutoConfigureMockMvc
class ReportApiTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtService jwt;
    @Autowired ReportRepository reports;

    long reporter;
    long seller;
    long productId;
    String token;

    @BeforeEach
    void setUp() {
        // Giống các test sản phẩm khác: dựng lại bảng products đủ cột để chèn dữ liệu bằng SQL.
        jdbc.execute("DROP TABLE IF EXISTS products");
        jdbc.execute("CREATE TABLE products (id BIGINT AUTO_INCREMENT PRIMARY KEY, seller_id BIGINT NOT NULL, "
                + "category_id INT NOT NULL, name VARCHAR(200) NOT NULL, description VARCHAR(2000) NOT NULL, price DECIMAL(12,0) NOT NULL, "
                + "condition_level VARCHAR(20) NOT NULL, pickup_location VARCHAR(255), status VARCHAR(20) NOT NULL, hidden_by VARCHAR(20), "
                + "violation_reason VARCHAR(500), edited_at TIMESTAMP, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, "
                + "version BIGINT DEFAULT 0 NOT NULL)");
        reports.deleteAll();
        reporter = user("rp.reporter@example.com", "0955000001");
        seller = user("rp.seller@example.com", "0955000002");
        jdbc.update("INSERT INTO products (seller_id, category_id, name, description, price, condition_level, status, created_at, updated_at) "
                + "VALUES (?, 1, 'Tai nghe Sony', 'mô tả', 450000, 'GOOD', 'SELLING', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", seller);
        productId = jdbc.queryForObject("SELECT id FROM products WHERE name = 'Tai nghe Sony'", Long.class);
        token = jwt.generateAccessToken(users.findByEmail("rp.reporter@example.com").orElseThrow());
    }

    long user(String email, String phone) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        if (exists == null || exists == 0) {
            jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, ?, 'Người dùng thử', ?, 'USER', 'ACTIVE')",
                    email, passwordEncoder.encode("12345678"), phone);
        }
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    MockHttpServletRequestBuilder send(String body) {
        return post("/api/reports").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    String productReport(String reason, String description) {
        return "{\"targetType\":\"PRODUCT\",\"productId\":" + productId + ",\"reason\":\"" + reason
                + "\",\"description\":" + (description == null ? "null" : "\"" + description + "\"") + "}";
    }

    // ===== Đăng nhập =====

    @Test
    void reportingNeedsALogin() throws Exception {
        mvc.perform(post("/api/reports").contentType(MediaType.APPLICATION_JSON).content(productReport("SCAM", "x")))
                .andExpect(status().isUnauthorized());
        assertThat(reports.count()).isZero();
    }

    // ===== Báo cáo sản phẩm =====

    @Test
    void reportingAProductCreatesAPendingReportAndReturns201() throws Exception {
        String body = mvc.perform(send(productReport("MISDESCRIBED", "  Ảnh không đúng mô tả  ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        List<Report> saved = reports.findAll();
        assertThat(saved).hasSize(1);
        Report report = saved.get(0);
        assertThat(report.getReporterId()).isEqualTo(reporter);
        assertThat(report.getTargetType()).isEqualTo(ReportTargetType.PRODUCT);
        assertThat(report.getProductId()).isEqualTo(productId);
        assertThat(report.getReportedUserId()).isNull();
        assertThat(report.getReason()).isEqualTo(ReportReason.MISDESCRIBED);
        assertThat(report.getDescription()).isEqualTo("Ảnh không đúng mô tả");
        assertThat(report.getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(report.getCreatedAt()).isNotNull();
        assertThat(body).contains(String.valueOf(report.getId()));
    }

    @Test
    void theDescriptionIsOptionalAndStoredAsEmptyWhenMissing() throws Exception {
        mvc.perform(send(productReport("SPAM", null))).andExpect(status().isCreated());
        mvc.perform(send("{\"targetType\":\"USER\",\"reportedUserId\":" + seller + ",\"reason\":\"OTHER\"}"))
                .andExpect(status().isCreated());

        assertThat(reports.findAll()).extracting(Report::getDescription).containsOnly("");
    }

    @Test
    void aSellerCannotReportTheirOwnProduct() throws Exception {
        long mine = jdbc.queryForObject("SELECT id FROM products WHERE seller_id = ?", Long.class, seller);
        String asSeller = jwt.generateAccessToken(users.findByEmail("rp.seller@example.com").orElseThrow());

        mvc.perform(post("/api/reports").header("Authorization", "Bearer " + asSeller).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"PRODUCT\",\"productId\":" + mine + ",\"reason\":\"SCAM\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SELF_REPORT"));
        assertThat(reports.count()).isZero();
    }

    @Test
    void aSecondPendingReportOfTheSameProductByTheSamePersonIsRejected() throws Exception {
        mvc.perform(send(productReport("SCAM", "lần 1"))).andExpect(status().isCreated());

        mvc.perform(send(productReport("SPAM", "lần 2")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_PENDING_REPORT"));
        assertThat(reports.count()).isEqualTo(1);
    }

    @Test
    void afterTheFirstReportIsHandledTheSameProductCanBeReportedAgain() throws Exception {
        mvc.perform(send(productReport("SCAM", "lần 1"))).andExpect(status().isCreated());
        jdbc.update("UPDATE reports SET status = 'RESOLVED'");

        mvc.perform(send(productReport("SCAM", "lần 2"))).andExpect(status().isCreated());
        assertThat(reports.count()).isEqualTo(2);
    }

    @Test
    void differentPeopleMayReportTheSameProduct() throws Exception {
        mvc.perform(send(productReport("SCAM", "a"))).andExpect(status().isCreated());
        long another = user("rp.another@example.com", "0955000003");
        String anotherToken = jwt.generateAccessToken(users.findByEmail("rp.another@example.com").orElseThrow());

        mvc.perform(post("/api/reports").header("Authorization", "Bearer " + anotherToken).contentType(MediaType.APPLICATION_JSON)
                        .content(productReport("SCAM", "b")))
                .andExpect(status().isCreated());
        assertThat(reports.count()).isEqualTo(2);
        assertThat(another).isNotEqualTo(reporter);
    }

    @Test
    void anUnknownProductIsNotFound() throws Exception {
        mvc.perform(send("{\"targetType\":\"PRODUCT\",\"productId\":999999,\"reason\":\"SCAM\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
    }

    // ===== Báo cáo người dùng =====

    @Test
    void reportingAUserCreatesAPendingReport() throws Exception {
        mvc.perform(send("{\"targetType\":\"USER\",\"reportedUserId\":" + seller + ",\"reason\":\"SCAM\",\"description\":\"Lừa đảo\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        Report report = reports.findAll().get(0);
        assertThat(report.getTargetType()).isEqualTo(ReportTargetType.USER);
        assertThat(report.getReportedUserId()).isEqualTo(seller);
        assertThat(report.getProductId()).isNull();
    }

    @Test
    void youCannotReportYourselfAndUnknownUsersAreNotFound() throws Exception {
        mvc.perform(send("{\"targetType\":\"USER\",\"reportedUserId\":" + reporter + ",\"reason\":\"SCAM\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SELF_REPORT"));
        mvc.perform(send("{\"targetType\":\"USER\",\"reportedUserId\":999999,\"reason\":\"SCAM\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void aSecondPendingReportOfTheSameUserIsRejected() throws Exception {
        String body = "{\"targetType\":\"USER\",\"reportedUserId\":" + seller + ",\"reason\":\"SCAM\"}";
        mvc.perform(send(body)).andExpect(status().isCreated());
        mvc.perform(send(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_PENDING_REPORT"));
    }

    // ===== Dữ liệu sai =====

    @Test
    void missingOrInvalidFieldsAreRejectedWithValidationError() throws Exception {
        List<String> bad = List.of(
                "{}",
                "{\"targetType\":\"PRODUCT\",\"productId\":" + productId + "}",
                "{\"reason\":\"SCAM\",\"productId\":" + productId + "}",
                "{\"targetType\":\"PRODUCT\",\"reason\":\"SCAM\"}",
                "{\"targetType\":\"USER\",\"reason\":\"SCAM\"}",
                "{\"targetType\":\"PRODUCT\",\"productId\":" + productId + ",\"reportedUserId\":" + seller + ",\"reason\":\"SCAM\"}",
                "{\"targetType\":\"USER\",\"reportedUserId\":" + seller + ",\"productId\":" + productId + ",\"reason\":\"SCAM\"}",
                "{\"targetType\":\"PRODUCT\",\"productId\":" + productId + ",\"reason\":\"KHONG_CO\"}",
                "{\"targetType\":\"SHOP\",\"productId\":" + productId + ",\"reason\":\"SCAM\"}",
                "{khong phai json");
        for (String body : bad) {
            mvc.perform(send(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        assertThat(reports.count()).isZero();
    }

    @Test
    void aDescriptionLongerThan1000CharactersIsRejected() throws Exception {
        mvc.perform(send(productReport("SCAM", "d".repeat(1001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.description").exists());
        mvc.perform(send(productReport("SCAM", "d".repeat(1000)))).andExpect(status().isCreated());
    }

    @Test
    void everyDocumentedReasonIsAccepted() throws Exception {
        for (ReportReason reason : ReportReason.values()) {
            reports.deleteAll();
            mvc.perform(send(productReport(reason.name(), "x"))).andExpect(status().isCreated());
        }
        assertThat(ReportReason.values()).contains(ReportReason.PROHIBITED_ITEM, ReportReason.MISDESCRIBED,
                ReportReason.SCAM, ReportReason.SPAM);
    }
}
