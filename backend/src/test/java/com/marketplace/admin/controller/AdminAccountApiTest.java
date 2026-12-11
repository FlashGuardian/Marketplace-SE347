package com.marketplace.admin.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.marketplace.audit.model.AuditLog;
import com.marketplace.audit.repository.AuditLogRepository;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.report.model.Report;
import com.marketplace.report.model.ReportReason;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminAccountApiTest {

    private static final String EMAIL_PREFIX = "admin-account-api-test-";
    private static final String ADMIN_EMAIL = EMAIL_PREFIX + "admin@example.com";
    private static final String OTHER_ADMIN_EMAIL = EMAIL_PREFIX + "other-admin@example.com";
    private static final String USER_EMAIL = EMAIL_PREFIX + "user@example.com";
    private static final String PASSWORD = "12345678";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private AuditLogRepository auditLogs;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ReportRepository reports;

    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() throws Exception {
        auditLogs.deleteAll();
        jdbc.update("DELETE FROM users WHERE email LIKE ?", EMAIL_PREFIX + "%");
        insertUser(ADMIN_EMAIL, "ADMIN", "0912000001", "Admin Account Fixture");
        insertUser(USER_EMAIL, "USER", "0912000002", "Regular Account Fixture");
        for (int i = 0; i < 25; i++) {
            String email = EMAIL_PREFIX + "listed-" + i + "@example.com";
            insertUser(email, "USER", String.format("092%08d", i), "Search Fixture Account " + i);
            if (i == 7 || i == 17) {
                jdbc.update("UPDATE users SET status = 'LOCKED' WHERE email = ?", email);
            }
        }
        adminToken = login(ADMIN_EMAIL);
        userToken = login(USER_EMAIL);
    }

    @Test
    void onlyAdminsCanListAccounts() throws Exception {
        mvc.perform(get("/api/admin/accounts")).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        long userId = userId(EMAIL_PREFIX + "listed-0@example.com");
        mvc.perform(get("/api/admin/accounts/" + userId)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/accounts/" + userId).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/accounts/" + userId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void auditLogListIsAdminOnlyPaginatedAndNewestFirst() throws Exception {
        long adminId = userId(ADMIN_EMAIL);
        long targetId = userId(USER_EMAIL);
        for (int i = 0; i < 23; i++) {
            auditLogs.save(new AuditLog(
                    adminId,
                    i % 2 == 0 ? "LOCK_USER" : "UNLOCK_USER",
                    AuditLog.TargetType.USER,
                    targetId,
                    "Thao tác kiểm tra " + i
            ));
        }
        auditLogs.flush();

        mvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(23))
                .andExpect(jsonPath("$.items.length()").value(20));

        mvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        String firstPage = mvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(23))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.items[0].adminId").value(adminId))
                .andExpect(jsonPath("$.items[0].targetType").value("USER"))
                .andExpect(jsonPath("$.items[0].targetId").value(targetId))
                .andExpect(jsonPath("$.items[0].createdAt").exists())
                .andReturn().getResponse().getContentAsString();
        JsonNode items = mapper.readTree(firstPage).get("items");
        List<Long> ids = ids(items);
        assertThat(ids).isSortedAccordingTo((left, right) -> right.compareTo(left));

        mvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("page", "2")
                        .queryParam("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(10));
    }

    @Test
    void auditLogListSupportsSearchAndCombinedFilters() throws Exception {
        long adminId = userId(ADMIN_EMAIL);
        long userId = userId(USER_EMAIL);
        long otherTargetId = userId(EMAIL_PREFIX + "listed-0@example.com");
        AuditLog match = auditLogs.saveAndFlush(new AuditLog(
                adminId, "LOCK_USER", AuditLog.TargetType.USER, userId, "Tài khoản bị khóa do vi phạm."
        ));
        auditLogs.saveAndFlush(new AuditLog(
                adminId, "UNLOCK_USER", AuditLog.TargetType.USER, userId, "Đã mở khóa tài khoản."
        ));
        auditLogs.saveAndFlush(new AuditLog(
                adminId, "LOCK_USER", AuditLog.TargetType.USER, otherTargetId, "Tài khoản bị khóa."
        ));

        mvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("query", "vi phạm")
                        .queryParam("adminId", String.valueOf(adminId))
                        .queryParam("targetType", "USER")
                        .queryParam("targetId", String.valueOf(userId))
                        .queryParam("from", match.getCreatedAt().minusSeconds(1).toString())
                        .queryParam("to", match.getCreatedAt().plusSeconds(1).toString())
                        .queryParam("sortBy", "action")
                        .queryParam("sortDirection", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(match.getId()))
                .andExpect(jsonPath("$.items[0].action").value("LOCK_USER"))
                .andExpect(jsonPath("$.items[0].reason").value("Tài khoản bị khóa do vi phạm."));
    }

    @Test
    void auditLogListRejectsInvalidPaginationFiltersAndSorting() throws Exception {
        for (String[] query : List.of(
                new String[]{"page", "0"},
                new String[]{"size", "51"},
                new String[]{"adminId", "0"},
                new String[]{"targetType", "INVALID"},
                new String[]{"sortBy", "unknown"},
                new String[]{"sortDirection", "SIDEWAYS"}
        )) {
            mvc.perform(get("/api/admin/audit-logs")
                            .header("Authorization", "Bearer " + adminToken)
                            .queryParam(query[0], query[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_AUDIT_LOG_QUERY"));
        }
        mvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("from", "2026-12-12T00:00:00")
                        .queryParam("to", "2026-12-11T00:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_AUDIT_LOG_QUERY"));
    }

    @Test
    void listDefaultsToTwentyAndReturnsSafeAccountFields() throws Exception {
        String body = mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items.length()").value(20))
                .andExpect(jsonPath("$.totalItems").value(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM users", Long.class)))
                .andReturn().getResponse().getContentAsString();

        JsonNode items = mapper.readTree(body).get("items");
        assertThat(items).isNotEmpty();
        JsonNode first = items.get(0);
        assertThat(first.has("id")).isTrue();
        assertThat(first.has("email")).isTrue();
        assertThat(first.has("fullName")).isTrue();
        assertThat(first.has("role")).isTrue();
        assertThat(first.has("status")).isTrue();
        assertThat(first.has("passwordHash")).isFalse();
        assertThat(first.has("tokenVersion")).isFalse();
        assertThat(first.has("phone")).isFalse();
    }

    @Test
    void listSupportsOneBasedPagesAndRejectsInvalidPageArguments() throws Exception {
        String firstPage = mvc.perform(get("/api/admin/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("size", "20"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String secondPage = mvc.perform(get("/api/admin/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("page", "2")
                        .queryParam("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andReturn().getResponse().getContentAsString();

        List<Long> firstIds = ids(mapper.readTree(firstPage).get("items"));
        List<Long> secondIds = ids(mapper.readTree(secondPage).get("items"));
        assertThat(firstIds).hasSize(20).isSorted();
        assertThat(secondIds).isNotEmpty().isSorted();
        assertThat(secondIds.get(0)).isGreaterThan(firstIds.get(firstIds.size() - 1));

        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + adminToken)
                        .queryParam("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PAGINATION"));
        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + adminToken)
                        .queryParam("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PAGINATION"));
        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + adminToken)
                        .queryParam("page", "bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void searchFiltersBeforePaginatingAndMatchesNamesAndEmailsWithoutCaseSensitivity() throws Exception {
        String nameSearch = mvc.perform(get("/api/admin/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("query", "SEARCH FIXTURE")
                        .queryParam("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(20))
                .andExpect(jsonPath("$.totalItems").value(25))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andReturn().getResponse().getContentAsString();
        String emailSearch = mvc.perform(get("/api/admin/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("query", "LISTED-")
                        .queryParam("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.totalItems").value(25))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andReturn().getResponse().getContentAsString();

        assertThat(mapper.readTree(nameSearch).get("items").get(0).get("fullName").asText())
                .contains("Search Fixture");
        assertThat(mapper.readTree(emailSearch).get("items").get(0).get("email").asText())
                .contains("listed-");

        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + adminToken)
                        .queryParam("query", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void statusFilterCanBeCombinedWithSearchAndPagination() throws Exception {
        String firstPage = mvc.perform(get("/api/admin/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("query", "LISTED-")
                        .queryParam("status", "LOCKED")
                        .queryParam("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].status").value("LOCKED"))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andReturn().getResponse().getContentAsString();
        String secondPage = mvc.perform(get("/api/admin/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .queryParam("query", "LISTED-")
                        .queryParam("status", "LOCKED")
                        .queryParam("page", "2")
                        .queryParam("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].status").value("LOCKED"))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andReturn().getResponse().getContentAsString();

        assertThat(ids(mapper.readTree(firstPage).get("items")))
                .doesNotContainAnyElementsOf(ids(mapper.readTree(secondPage).get("items")));

        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + adminToken)
                        .queryParam("status", "SUSPENDED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void accountDetailsIncludeAvatarAndRelatedCountsButNeverPasswordData() throws Exception {
        long targetId = userId(EMAIL_PREFIX + "listed-0@example.com");
        long otherId = userId(EMAIL_PREFIX + "listed-1@example.com");
        long adminId = userId(ADMIN_EMAIL);
        String avatarUrl = "https://example.test/avatars/account.png";
        jdbc.update("UPDATE users SET avatar_url = ? WHERE id = ?", avatarUrl, targetId);

        long targetProductOne = insertProduct(targetId, "Target product one");
        long targetProductTwo = insertProduct(targetId, "Target product two");
        long otherProduct = insertProduct(otherId, "Other user's product");

        createOrder(targetId, otherId);
        createOrder(targetId, otherId);
        createOrder(otherId, targetId);
        createOrder(otherId, targetId);
        createOrder(otherId, targetId);

        reports.saveAndFlush(Report.ofUser(adminId, targetId, ReportReason.SCAM, "Direct report"));
        reports.saveAndFlush(Report.ofProduct(adminId, targetProductOne, ReportReason.MISDESCRIBED, "Target listing report"));
        reports.saveAndFlush(Report.ofProduct(adminId, targetProductTwo, ReportReason.SPAM, "Another target listing report"));
        reports.saveAndFlush(Report.ofUser(targetId, otherId, ReportReason.OTHER, "Filed by target, not against target"));
        reports.saveAndFlush(Report.ofProduct(adminId, otherProduct, ReportReason.SPAM, "Report against another seller"));

        String response = mvc.perform(get("/api/admin/accounts/" + targetId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(targetId))
                .andExpect(jsonPath("$.fullName").value("Search Fixture Account 0"))
                .andExpect(jsonPath("$.email").value(EMAIL_PREFIX + "listed-0@example.com"))
                .andExpect(jsonPath("$.phone").value("09200000000"))
                .andExpect(jsonPath("$.avatarUrl").value(avatarUrl))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.buyingOrderCount").value(2))
                .andExpect(jsonPath("$.sellingOrderCount").value(3))
                .andExpect(jsonPath("$.productCount").value(2))
                .andExpect(jsonPath("$.reportCount").value(3))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.tokenVersion").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        JsonNode account = mapper.readTree(response);
        assertThat(account.has("password")).isFalse();
    }

    @Test
    void accountDetailsReturnNotFoundForUnknownUser() throws Exception {
        mvc.perform(get("/api/admin/accounts/9223372036854775807")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void lockingRequiresAValidReasonAndDoesNotChangeTheAccountWhenInvalid() throws Exception {
        long userId = userId(USER_EMAIL);
        for (String body : List.of(
                "{}",
                "{\"lockReason\":\"\"}",
                "{\"lockReason\":\"   \"}",
                "{\"lockReason\":\"" + "x".repeat(501) + "\"}"
        )) {
            mvc.perform(patch("/api/admin/accounts/" + userId + "/lock")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields.lockReason").exists());
        }

        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, userId))
                .isEqualTo("ACTIVE");
        assertThat(notificationCount(userId, "ACCOUNT_LOCKED")).isZero();
    }

    @Test
    void adminsCannotLockThemselvesOrOtherAdmins() throws Exception {
        insertUser(OTHER_ADMIN_EMAIL, "ADMIN", "0912000003", "Other Admin Fixture");
        long adminId = userId(ADMIN_EMAIL);
        long otherAdminId = userId(OTHER_ADMIN_EMAIL);
        String lockBody = "{\"lockReason\":\"Policy violations\"}";

        for (long targetId : List.of(adminId, otherAdminId)) {
            mvc.perform(patch("/api/admin/accounts/" + targetId + "/lock")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(lockBody))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCOUNT_LOCK_NOT_ALLOWED"));
        }

        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, adminId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, otherAdminId))
                .isEqualTo("ACTIVE");
        assertThat(notificationCount(adminId, "ACCOUNT_LOCKED")).isZero();
        assertThat(notificationCount(otherAdminId, "ACCOUNT_LOCKED")).isZero();

        jdbc.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", otherAdminId);
        mvc.perform(patch("/api/admin/accounts/" + otherAdminId + "/lock")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lockBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCK_NOT_ALLOWED"));
        assertThat(notificationCount(otherAdminId, "ACCOUNT_LOCKED")).isZero();
    }

    @Test
    void lockAndUnlockRequireAdminAndNotifyTheAffectedUserInVietnamese() throws Exception {
        long userId = userId(USER_EMAIL);
        String lockPath = "/api/admin/accounts/" + userId + "/lock";
        String unlockPath = "/api/admin/accounts/" + userId + "/unlock";
        String lockReason = "Repeated policy violations";
        String lockBody = "{\"lockReason\":\"" + lockReason + "\"}";
        long initialTokenVersion = jdbc.queryForObject(
                "SELECT token_version FROM users WHERE id = ?", Long.class, userId);
        String preLockLogin = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + USER_EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String preLockRefreshToken = mapper.readTree(preLockLogin).get("refreshToken").asText();

        mvc.perform(patch(lockPath).contentType(MediaType.APPLICATION_JSON).content(lockBody))
                .andExpect(status().isForbidden());
        mvc.perform(patch(lockPath).header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON).content(lockBody))
                .andExpect(status().isForbidden());
        mvc.perform(patch(unlockPath)).andExpect(status().isForbidden());

        mvc.perform(patch(lockPath).header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(lockBody))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, userId))
                .isEqualTo("LOCKED");
        assertThat(jdbc.queryForObject("SELECT lock_reason FROM users WHERE id = ?", String.class, userId))
                .isEqualTo(lockReason);
        assertThat(jdbc.queryForObject("SELECT token_version FROM users WHERE id = ?", Long.class, userId))
                .isEqualTo(initialTokenVersion + 1);
        assertThat(notificationCount(userId, "ACCOUNT_LOCKED")).isEqualTo(1);
        assertThat(notificationField(userId, "ACCOUNT_LOCKED", "title")).isEqualTo("Tài khoản bị khóa");
        assertThat(notificationField(userId, "ACCOUNT_LOCKED", "content"))
                .contains("Tài khoản của bạn đã bị khóa", lockReason);
        assertThat(auditForUser(userId))
                .singleElement()
                .satisfies(audit -> {
                    assertThat(audit.getAdminId()).isEqualTo(userId(ADMIN_EMAIL));
                    assertThat(audit.getAction()).isEqualTo("LOCK_USER");
                    assertThat(audit.getReason()).isEqualTo(
                            "Tài khoản bị khóa theo lý do do quản trị viên ghi nhận.");
                });
        mvc.perform(get("/api/admin/accounts/" + userId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lockReason").value(lockReason));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + USER_EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("This account has been locked"));
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + preLockRefreshToken + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("This account has been locked"));

        mvc.perform(patch(lockPath).header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(lockBody))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT token_version FROM users WHERE id = ?", Long.class, userId))
                .isEqualTo(initialTokenVersion + 1);
        assertThat(notificationCount(userId, "ACCOUNT_LOCKED")).isEqualTo(1);
        assertThat(auditForUser(userId)).hasSize(1);

        mvc.perform(patch(unlockPath).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, userId))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT lock_reason FROM users WHERE id = ?", String.class, userId))
                .isNull();
        assertThat(jdbc.queryForObject("SELECT token_version FROM users WHERE id = ?", Long.class, userId))
                .isEqualTo(initialTokenVersion + 2);
        assertThat(notificationCount(userId, "ACCOUNT_UNLOCKED")).isEqualTo(1);
        assertThat(notificationField(userId, "ACCOUNT_UNLOCKED", "title")).isEqualTo("Tài khoản được mở khóa");
        assertThat(notificationField(userId, "ACCOUNT_UNLOCKED", "content"))
                .contains("Tài khoản của bạn đã được mở khóa");
        assertThat(auditForUser(userId))
                .hasSize(2)
                .anySatisfy(audit -> {
                    assertThat(audit.getAdminId()).isEqualTo(userId(ADMIN_EMAIL));
                    assertThat(audit.getAction()).isEqualTo("UNLOCK_USER");
                    assertThat(audit.getReason()).isEqualTo(
                            "Tài khoản được mở khóa theo quyết định của quản trị viên.");
                });
        mvc.perform(get("/api/admin/accounts/" + userId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lockReason").value(nullValue()));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized());

        String refreshedToken = login(USER_EMAIL);
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + refreshedToken))
                .andExpect(status().isOk());

        mvc.perform(patch(unlockPath).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertThat(notificationCount(userId, "ACCOUNT_UNLOCKED")).isEqualTo(1);
    }

    @Test
    void lockingCancelsPendingAndConfirmedOrdersForEitherRole() throws Exception {
        long userId = userId(USER_EMAIL);
        long adminId = userId(ADMIN_EMAIL);
        long otherId = userId(EMAIL_PREFIX + "listed-0@example.com");
        Order pendingBuyerOrder = createOrder(userId, adminId, OrderStatus.PENDING);
        Order confirmedBuyerOrder = createOrder(userId, adminId, OrderStatus.CONFIRMED);
        Order pendingSellerOrder = createOrder(adminId, userId, OrderStatus.PENDING);
        Order confirmedSellerOrder = createOrder(adminId, userId, OrderStatus.CONFIRMED);
        Order shippingOrder = createOrder(userId, adminId, OrderStatus.SHIPPING);
        Order unrelatedOrder = createOrder(adminId, otherId, OrderStatus.PENDING);

        mvc.perform(patch("/api/admin/accounts/" + userId + "/lock")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lockReason\":\"Policy violations\"}"))
                .andExpect(status().isNoContent());

        for (Order cancelled : List.of(
                pendingBuyerOrder, confirmedBuyerOrder, pendingSellerOrder, confirmedSellerOrder)) {
            Order result = orders.findById(cancelled.getId()).orElseThrow();
            assertThat(result.getStatus()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(result.getCancelSource()).isEqualTo(Order.CancelSource.SYSTEM);
            assertThat(result.getCancelReason()).contains("Tài khoản", "đã bị khóa");
            assertThat(result.getCancelledAt()).isNotNull();
        }
        assertThat(orders.findById(shippingOrder.getId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.SHIPPING);
        assertThat(orders.findById(unrelatedOrder.getId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.PENDING);
        assertThat(notificationCount(userId, "ORDER_CANCELLED")).isEqualTo(4);
        assertThat(notificationCount(adminId, "ORDER_CANCELLED")).isEqualTo(4);

        mvc.perform(patch("/api/admin/accounts/" + userId + "/unlock")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        for (Order cancelled : List.of(
                pendingBuyerOrder, confirmedBuyerOrder, pendingSellerOrder, confirmedSellerOrder)) {
            assertThat(orders.findById(cancelled.getId()).orElseThrow().getStatus())
                    .isEqualTo(OrderStatus.CANCELLED);
        }
    }

    @Test
    void lockingOrUnlockingAnUnknownAccountReturnsNotFound() throws Exception {
        String lockBody = "{\"lockReason\":\"Policy violations\"}";
        mvc.perform(patch("/api/admin/accounts/9223372036854775807/lock")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(lockBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        mvc.perform(patch("/api/admin/accounts/9223372036854775807/unlock")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }

    private void insertUser(String email, String role, String phone, String fullName) {
        jdbc.update(
                "INSERT INTO users (email, password_hash, full_name, phone, role, status) "
                        + "VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                email, passwordEncoder.encode(PASSWORD), fullName, phone, role);
    }

    private long notificationCount(long userId, String type) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND type = ?",
                Long.class,
                userId,
                type
        );
    }

    private String notificationField(long userId, String type, String field) {
        return jdbc.queryForObject(
                "SELECT " + field + " FROM notifications WHERE user_id = ? AND type = ?",
                String.class,
                userId,
                type
        );
    }

    private List<AuditLog> auditForUser(long userId) {
        return auditLogs.findAll().stream()
                .filter(audit -> audit.getTargetType() == AuditLog.TargetType.USER)
                .filter(audit -> audit.getTargetId().equals(userId))
                .toList();
    }

    private long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private long insertProduct(long sellerId, String name) {
        long id = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) + 1 FROM products", Long.class);
        jdbc.update(
                "INSERT INTO products (id, seller_id, name, price, status) VALUES (?, ?, ?, ?, 'SELLING')",
                id, sellerId, name, BigDecimal.valueOf(5000));
        return id;
    }

    private Order createOrder(long buyerId, long sellerId) {
        return createOrder(buyerId, sellerId, OrderStatus.PENDING);
    }

    private Order createOrder(long buyerId, long sellerId, OrderStatus status) {
        String orderCode = "AA" + UUID.randomUUID().toString().replace("-", "").substring(0, 18);
        Order order = new Order(
                orderCode,
                buyerId,
                sellerId,
                "Account details test",
                "0900000000",
                "Test address",
                Order.DeliveryMethod.MEET,
                BigDecimal.valueOf(5000),
                LocalDateTime.now().plusDays(2)
        );
        if (status == OrderStatus.CONFIRMED || status == OrderStatus.SHIPPING) {
            order.transitionTo(OrderStatus.CONFIRMED, sellerId, null, LocalDateTime.now());
        }
        if (status == OrderStatus.SHIPPING) {
            order.transitionTo(OrderStatus.SHIPPING, sellerId, null, LocalDateTime.now());
        }
        return orders.saveAndFlush(order);
    }

    private String login(String email) throws Exception {
        String response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("accessToken").asText();
    }

    private static List<Long> ids(JsonNode items) {
        List<Long> result = new ArrayList<>();
        items.forEach(item -> result.add(item.get("id").asLong()));
        return result;
    }
}
