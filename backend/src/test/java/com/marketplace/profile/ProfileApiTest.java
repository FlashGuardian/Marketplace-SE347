package com.marketplace.profile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.marketplace.profile.service.UserAvatarStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = "app.upload.user-avatar-dir=target/test-user-avatars")
class ProfileApiTest {

    private static final Path AVATAR_DIRECTORY = Path.of("target", "test-user-avatars");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAvatarStorage avatarStorage;

    private final List<Long> testUserIds = new ArrayList<>();

    @AfterEach
    void cleanUpAvatarFiles() {
        testUserIds.forEach(avatarStorage::deleteAllVersions);
        testUserIds.clear();
    }

    @Test
    void profileEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileRequest("Updated Name", uniquePhone())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(jpegFile())
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        }))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/users/me/avatar"))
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
    void avatarUploadUsesImageSignatureAndUserIdFilenameAndCanBeDeleted() throws Exception {
        String accessToken = registerAndGetAccessToken(uniqueEmail(), uniquePhone());
        long userId = getCurrentUserId(accessToken);

        String jpegUrl = "/uploads/user_avatar/" + userId + ".jpg";
        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "not-an-image.txt", "text/plain", jpegBytes()))
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(jpegUrl));

        assertTrue(Files.exists(AVATAR_DIRECTORY.resolve(userId + ".jpg")));
        mockMvc.perform(get(jpegUrl)).andExpect(status().isOk());

        String pngUrl = "/uploads/user_avatar/" + userId + ".png";
        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "avatar.png", "image/png", pngBytes()))
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(pngUrl));

        assertFalse(Files.exists(AVATAR_DIRECTORY.resolve(userId + ".jpg")));
        assertTrue(Files.exists(AVATAR_DIRECTORY.resolve(userId + ".png")));

        mockMvc.perform(delete("/api/users/me/avatar")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(nullValue()));

        assertFalse(Files.exists(AVATAR_DIRECTORY.resolve(userId + ".png")));
    }

    @Test
    void avatarUploadRejectsUnsupportedImageSignatures() throws Exception {
        String accessToken = registerAndGetAccessToken(uniqueEmail(), uniquePhone());

        mockMvc.perform(multipart("/api/users/me/avatar")
                        .file(new MockMultipartFile(
                                "file",
                                "avatar.png",
                                "image/png",
                                "GIF89a".getBytes()
                        ))
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IMAGE_TYPE"));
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

        var json = objectMapper.readTree(response);
        testUserIds.add(json.get("userId").asLong());
        return json.get("accessToken").asText();
    }

    private long getCurrentUserId(String accessToken) throws Exception {
        String response = mockMvc.perform(get("/api/users/me")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("userId").asLong();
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

    private MockMultipartFile jpegFile() {
        return new MockMultipartFile("file", "avatar.jpg", "image/jpeg", jpegBytes());
    }

    private byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    }

    private byte[] pngBytes() {
        return new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    }
}
