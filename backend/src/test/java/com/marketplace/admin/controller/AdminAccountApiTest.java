package com.marketplace.admin.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminAccountApiTest {

    private static final String EMAIL_PREFIX = "admin-account-api-test-";
    private static final String ADMIN_EMAIL = EMAIL_PREFIX + "admin@example.com";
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

    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() throws Exception {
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

    private void insertUser(String email, String role, String phone, String fullName) {
        jdbc.update(
                "INSERT INTO users (email, password_hash, full_name, phone, role, status) "
                        + "VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                email, passwordEncoder.encode(PASSWORD), fullName, phone, role);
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
