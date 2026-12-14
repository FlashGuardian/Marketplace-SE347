package com.marketplace.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest
class PasswordChangeApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void changePasswordRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordChangeRequest("12345678", "newPassword123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void successfulChangeStoresNewPasswordAndRevokesExistingSessions() throws Exception {
        String email = uniqueEmail();
        TokenPair existingTokens = register(email);

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(existingTokens.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordChangeRequest("12345678", "newPassword123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed successfully. Please sign in again."))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist());

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", bearer(existingTokens.accessToken())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(existingTokens.refreshToken())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest(email, "12345678")))
                .andExpect(status().isUnauthorized());

        String newAccessToken = loginAndGetAccessToken(email, "newPassword123");
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", bearer(newAccessToken)))
                .andExpect(status().isOk());
    }

    @Test
    void incorrectCurrentPasswordDoesNotChangeThePassword() throws Exception {
        String email = uniqueEmail();
        register(email);

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(loginAndGetAccessToken(email, "12345678")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordChangeRequest("incorrectPassword", "newPassword123")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest(email, "12345678")))
                .andExpect(status().isOk());
    }

    @Test
    void changePasswordRejectsReusingTheCurrentPassword() throws Exception {
        String email = uniqueEmail();
        String accessToken = register(email).accessToken();

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordChangeRequest("12345678", "12345678")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void changePasswordValidatesTheNewPassword() throws Exception {
        String accessToken = register(uniqueEmail()).accessToken();

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordChangeRequest("12345678", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.newPassword").exists());
    }

    private TokenPair register(String email) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Password Test User",
                                  "email": "%s",
                                  "phone": "%s",
                                  "password": "12345678"
                                }
                                """.formatted(email, uniquePhone())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return new TokenPair(json.get("accessToken").asText(), json.get("refreshToken").asText());
    }

    private String loginAndGetAccessToken(String email, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest(email, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private String passwordChangeRequest(String currentPassword, String newPassword) {
        return """
                {
                  "currentPassword": "%s",
                  "newPassword": "%s"
                }
                """.formatted(currentPassword, newPassword);
    }

    private String loginRequest(String email, String password) {
        return """
                {
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(email, password);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String uniqueEmail() {
        return "password." + UUID.randomUUID() + "@example.com";
    }

    private String uniquePhone() {
        return "09" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000));
    }

    private record TokenPair(String accessToken, String refreshToken) {
    }
}
