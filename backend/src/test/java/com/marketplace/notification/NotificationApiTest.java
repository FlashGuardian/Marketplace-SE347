package com.marketplace.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.marketplace.notification.model.NotificationRefType;
import com.marketplace.notification.model.NotificationType;
import com.marketplace.notification.repository.NotificationRepository;
import com.marketplace.notification.service.NotificationService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Thông báo trong hệ thống (NT.1 đến NT.4) qua HTTP, và hàm notify dùng chung cho các module khác. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationApiTest {

    static final String PASSWORD = "12345678";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired NotificationRepository repository;
    @Autowired NotificationService service;
    @Autowired ObjectMapper mapper;

    long me;
    long other;
    String token;

    @BeforeEach
    void setUp() throws Exception {
        repository.deleteAll();
        me = user("nt.me@example.com", "0944000001");
        other = user("nt.other@example.com", "0944000002");
        token = login("nt.me@example.com");
    }

    long user(String email, String phone) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        if (exists == null || exists == 0) {
            jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, ?, 'Người dùng thử', ?, 'USER', 'ACTIVE')",
                    email, passwordEncoder.encode(PASSWORD), phone);
        }
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    String login(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("accessToken").asText();
    }

    MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token);
    }

    void notifyOrder(long userId, String content, long orderId) {
        service.notify(userId, NotificationType.ORDER_CREATED, content, NotificationRefType.ORDER, orderId);
    }

    // ===== Chỉ người đăng nhập =====

    @Test
    void everyNotificationEndpointNeedsALogin() throws Exception {
        mvc.perform(get("/api/notifications")).andExpect(status().isForbidden());
        mvc.perform(get("/api/notifications/unread-count")).andExpect(status().isForbidden());
        mvc.perform(post("/api/notifications/1/read")).andExpect(status().isForbidden());
        mvc.perform(post("/api/notifications/read-all")).andExpect(status().isForbidden());
    }

    // ===== NT.1 Danh sách =====

    @Test
    void listShowsOnlyMyNotificationsNewestFirstWithTheDocumentedFields() throws Exception {
        notifyOrder(me, "Đơn A", 1);
        notifyOrder(other, "Đơn của người khác", 2);
        notifyOrder(me, "Đơn B", 3);

        mvc.perform(auth(get("/api/notifications")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items[*].content", contains("Đơn B", "Đơn A")))
                .andExpect(jsonPath("$.items[0].id").isNumber())
                .andExpect(jsonPath("$.items[0].type").value("ORDER_CREATED"))
                .andExpect(jsonPath("$.items[0].title").value("Có đơn hàng mới"))
                .andExpect(jsonPath("$.items[0].refType").value("ORDER"))
                .andExpect(jsonPath("$.items[0].refId").value(3))
                .andExpect(jsonPath("$.items[0].isRead").value(false))
                .andExpect(jsonPath("$.items[0].createdAt").exists());
    }

    @Test
    void isReadFilterSeparatesUnreadFromRead() throws Exception {
        notifyOrder(me, "Chưa đọc 1", 1);
        notifyOrder(me, "Sẽ đọc", 2);
        notifyOrder(me, "Chưa đọc 2", 3);
        long toRead = repository.findAll().stream().filter(n -> n.getContent().equals("Sẽ đọc")).findFirst().orElseThrow().getId();
        mvc.perform(auth(post("/api/notifications/" + toRead + "/read"))).andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/notifications").param("isRead", "false")))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[*].content", contains("Chưa đọc 2", "Chưa đọc 1")));
        mvc.perform(auth(get("/api/notifications").param("isRead", "true")))
                .andExpect(jsonPath("$.items[*].content", contains("Sẽ đọc")))
                .andExpect(jsonPath("$.items[0].isRead").value(true));
    }

    @Test
    void paginationUsesPagesFromOne() throws Exception {
        for (int i = 1; i <= 25; i++) {
            notifyOrder(me, "Thông báo " + String.format("%02d", i), i);
        }

        mvc.perform(auth(get("/api/notifications").param("page", "3").param("size", "10")))
                .andExpect(jsonPath("$.items", hasSize(5)))
                .andExpect(jsonPath("$.items[0].content").value("Thông báo 05"))
                .andExpect(jsonPath("$.totalItems").value(25))
                .andExpect(jsonPath("$.totalPages").value(3));
        mvc.perform(auth(get("/api/notifications")))
                .andExpect(jsonPath("$.items", hasSize(20)));
    }

    @Test
    void invalidParametersAreRejected() throws Exception {
        for (String[] bad : new String[][]{{"page", "0"}, {"size", "0"}, {"size", "51"}}) {
            mvc.perform(auth(get("/api/notifications").param(bad[0], bad[1])))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_PAGINATION"));
        }
        mvc.perform(auth(get("/api/notifications").param("isRead", "maybe")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    // ===== NT.2 Số chưa đọc =====

    @Test
    void unreadCountCountsOnlyMyUnreadOnes() throws Exception {
        mvc.perform(auth(get("/api/notifications/unread-count")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));

        notifyOrder(me, "A", 1);
        notifyOrder(me, "B", 2);
        notifyOrder(other, "Của người khác", 3);

        mvc.perform(auth(get("/api/notifications/unread-count")))
                .andExpect(jsonPath("$.count").value(2));
    }

    // ===== NT.3 Đánh dấu đã đọc =====

    @Test
    void markingOneAsReadPersistsAndIsRepeatable() throws Exception {
        notifyOrder(me, "A", 1);
        long id = repository.findAll().get(0).getId();

        mvc.perform(auth(post("/api/notifications/" + id + "/read"))).andExpect(status().isNoContent());
        mvc.perform(auth(post("/api/notifications/" + id + "/read"))).andExpect(status().isNoContent());

        assertThat(repository.findById(id).orElseThrow().isRead()).isTrue();
        mvc.perform(auth(get("/api/notifications/unread-count"))).andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void anotherUsersNotificationOrAnUnknownOneIsNotFoundAndStaysUnchanged() throws Exception {
        notifyOrder(other, "Của người khác", 1);
        long othersId = repository.findAll().get(0).getId();

        mvc.perform(auth(post("/api/notifications/" + othersId + "/read")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
        mvc.perform(auth(post("/api/notifications/999999/read")))
                .andExpect(status().isNotFound());

        assertThat(repository.findById(othersId).orElseThrow().isRead()).isFalse();
    }

    // ===== NT.4 Đánh dấu tất cả =====

    @Test
    void readAllMarksOnlyMyNotifications() throws Exception {
        notifyOrder(me, "A", 1);
        notifyOrder(me, "B", 2);
        notifyOrder(other, "Của người khác", 3);

        mvc.perform(auth(post("/api/notifications/read-all"))).andExpect(status().isNoContent());

        mvc.perform(auth(get("/api/notifications/unread-count"))).andExpect(jsonPath("$.count").value(0));
        assertThat(repository.countByUserIdAndRead(other, false)).isEqualTo(1);
    }

    // ===== Gửi thông báo từ module khác =====

    @Test
    void notifyCreatesAnUnreadNotificationWithTheTypeLabelAsTitle() {
        var saved = service.notify(me, NotificationType.ORDER_COMPLETED, "Nội dung", NotificationRefType.ORDER, 7L);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getTitle()).isEqualTo("Đơn hoàn thành");
        assertThat(saved.getType()).isEqualTo("ORDER_COMPLETED");
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getRefType()).isEqualTo(NotificationRefType.ORDER);
    }

    @Test
    void notifyAcceptsNoContentOrReferenceAndTrimsLongContent() {
        var bare = service.notify(me, NotificationType.ACCOUNT_LOCKED, null, null, null);
        assertThat(bare.getContent()).isNull();
        assertThat(bare.getRefType()).isNull();

        var longOne = service.notify(me, NotificationType.NEW_MESSAGE, "x".repeat(900), null, null);
        assertThat(longOne.getContent()).hasSize(500).endsWith("…");
    }
}
