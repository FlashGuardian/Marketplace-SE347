package com.marketplace.profile;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest
class ProfileApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void profileEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileRequest("Updated Name", uniquePhone())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getProfileReturnsSafeFieldsForTheAuthenticatedUser() throws Exception {
        String email = uniqueEmail();
        String phone = uniquePhone();
        String accessToken = registerAndGetAccessToken(email, phone);

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Profile User"))
                .andExpect(jsonPath("$.phone").value(phone))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.role").doesNotExist())
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist());
    }

    @Test
    void updateProfilePersistsNameAndPhoneWithoutChangingEmail() throws Exception {
        String email = uniqueEmail();
        String accessToken = registerAndGetAccessToken(email, uniquePhone());
        String updatedPhone = uniquePhone();

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileRequest("Updated Profile", updatedPhone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Updated Profile"))
                .andExpect(jsonPath("$.phone").value(updatedPhone))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.role").doesNotExist());

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Updated Profile"))
                .andExpect(jsonPath("$.phone").value(updatedPhone));
    }

    @Test
    void updateProfileAllowsKeepingTheCurrentPhone() throws Exception {
        String email = uniqueEmail();
        String phone = uniquePhone();
        String accessToken = registerAndGetAccessToken(email, phone);

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileRequest("Updated Profile", phone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value(phone));
    }

    @Test
    void updateProfileRejectsInvalidNameAndPhone() throws Exception {
        String accessToken = registerAndGetAccessToken(uniqueEmail(), uniquePhone());

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileRequest("", "invalid-phone")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Request validation failed"))
                .andExpect(jsonPath("$.fields.fullName").exists())
                .andExpect(jsonPath("$.fields.phone").exists());
    }

    @Test
    void updateProfileRejectsPhoneAlreadyUsedByAnotherAccount() throws Exception {
        String existingPhone = uniquePhone();
        registerAndGetAccessToken(uniqueEmail(), existingPhone);
        String accessToken = registerAndGetAccessToken(uniqueEmail(), uniquePhone());

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileRequest("Updated Profile", existingPhone)))
                .andExpect(status().isConflict());
    }

    private String registerAndGetAccessToken(String email, String phone) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Profile User",
                                  "email": "%s",
                                  "phone": "%s",
                                  "password": "12345678"
                                }
                                """.formatted(email, phone)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private String profileRequest(String fullName, String phone) {
        return """
                {
                  "fullName": "%s",
                  "phone": "%s"
                }
                """.formatted(fullName, phone);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String uniqueEmail() {
        return "profile." + UUID.randomUUID() + "@example.com";
    }

    private String uniquePhone() {
        return "09" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000));
    }
}
