package com.marketplace.chat;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ChatApiTest {

    private static final String PASSWORD = "12345678";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    ObjectMapper mapper;

    RegisteredUser me;
    RegisteredUser other;
    RegisteredUser outsider;

    @BeforeEach
    void setUp() throws Exception {
        createChatTables();
        jdbc.update("DELETE FROM messages");
        jdbc.update("DELETE FROM conversations");
        me = createUser("Me");
        other = createUser("Other");
        outsider = createUser("Outsider");
    }

    @Test
    void everyChatEndpointRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/chat/conversations"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/chat/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":1}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/chat/conversations/1/messages"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/chat/conversations/1/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Hello\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void startingConversationIsIdempotentForEitherParticipant() throws Exception {
        long firstId = startConversation(me, other.id());
        long reverseId = startConversation(other, me.id());

        org.junit.jupiter.api.Assertions.assertEquals(firstId, reverseId);
        org.junit.jupiter.api.Assertions.assertEquals(1,
                jdbc.queryForObject("SELECT COUNT(*) FROM conversations", Integer.class));
        org.junit.jupiter.api.Assertions.assertEquals(me.id(),
                jdbc.queryForObject("SELECT user1_id FROM conversations WHERE id = ?", Long.class, firstId));
        org.junit.jupiter.api.Assertions.assertEquals(other.id(),
                jdbc.queryForObject("SELECT user2_id FROM conversations WHERE id = ?", Long.class, firstId));
    }

    @Test
    void startingConversationRejectsInvalidRecipients() throws Exception {
        mvc.perform(auth(me, post("/api/chat/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("userId", me.id())))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CHAT_SELF"));

        mvc.perform(auth(me, post("/api/chat/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        mvc.perform(auth(me, post("/api/chat/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":999999999}")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void conversationListShowsLatestMessageAndUnreadCountForCurrentUser() throws Exception {
        long conversationId = startConversation(me, other.id());
        sendMessage(other, conversationId, "Hello from the other user");

        mvc.perform(auth(me, get("/api/chat/conversations")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(conversationId))
                .andExpect(jsonPath("$[0].otherUser.id").value(other.id()))
                .andExpect(jsonPath("$[0].otherUser.fullName").value(other.fullName()))
                .andExpect(jsonPath("$[0].lastMessage").value("Hello from the other user"))
                .andExpect(jsonPath("$[0].unreadCount").value(1));

        mvc.perform(auth(me, get("/api/chat/conversations/" + conversationId + "/messages")))
                .andExpect(status().isOk());

        mvc.perform(auth(me, get("/api/chat/conversations")))
                .andExpect(jsonPath("$[0].unreadCount").value(0));
    }

    @Test
    void messageHistoryIsChronologicalAndMarksIncomingMessagesRead() throws Exception {
        long conversationId = startConversation(me, other.id());
        sendMessage(other, conversationId, "First");
        sendMessage(me, conversationId, "Second");

        mvc.perform(auth(me, get("/api/chat/conversations/" + conversationId + "/messages")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.otherUser.id").value(other.id()))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[*].content", contains("First", "Second")))
                .andExpect(jsonPath("$.items[0].mine").value(false))
                .andExpect(jsonPath("$.items[1].mine").value(true));

        org.junit.jupiter.api.Assertions.assertEquals(1,
                jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE sender_id = ? AND is_read = TRUE",
                        Integer.class, other.id()));
    }

    @Test
    void nonParticipantsCannotReadOrSendMessages() throws Exception {
        long conversationId = startConversation(me, other.id());

        mvc.perform(auth(outsider, get("/api/chat/conversations/" + conversationId + "/messages")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CONVERSATION_NOT_FOUND"));
        mvc.perform(auth(outsider, post("/api/chat/conversations/" + conversationId + "/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Not allowed\"}")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CONVERSATION_NOT_FOUND"));
    }

    @Test
    void sendingTrimsContentAndRejectsEmptyOrOversizedMessages() throws Exception {
        long conversationId = startConversation(me, other.id());

        mvc.perform(auth(me, post("/api/chat/conversations/" + conversationId + "/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("content", "  Hello  ")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Hello"))
                .andExpect(jsonPath("$.mine").value(true));

        mvc.perform(auth(me, post("/api/chat/conversations/" + conversationId + "/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("content", "   ")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPTY_MESSAGE"));

        mvc.perform(auth(me, post("/api/chat/conversations/" + conversationId + "/messages")
                        .content(mapper.writeValueAsString(Map.of("content", "x".repeat(1001)))))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MESSAGE_TOO_LONG"));

        org.junit.jupiter.api.Assertions.assertEquals(1,
                jdbc.queryForObject("SELECT COUNT(*) FROM messages", Integer.class));
    }

    private RegisteredUser createUser(String name) throws Exception {
        String email = "chat-" + UUID.randomUUID() + "@example.com";
        String phone = String.format("%015d", Math.abs(UUID.randomUUID().getMostSignificantBits())
                % 1_000_000_000_000_000L);
        jdbc.update("""
                        INSERT INTO users (email, password_hash, full_name, phone, role, status)
                        VALUES (?, ?, ?, ?, 'USER', 'ACTIVE')
                        """,
                email, passwordEncoder.encode(PASSWORD), name, phone);
        long id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        String response = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new RegisteredUser(id, email, name, mapper.readTree(response).get("accessToken").asText());
    }

    private long startConversation(RegisteredUser sender, long recipientId) throws Exception {
        String response = mvc.perform(auth(sender, post("/api/chat/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("userId", recipientId)))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }

    private void sendMessage(RegisteredUser sender, long conversationId, String content) throws Exception {
        mvc.perform(auth(sender, post("/api/chat/conversations/" + conversationId + "/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("content", content)))))
                .andExpect(status().isOk());
    }

    private MockHttpServletRequestBuilder auth(
            RegisteredUser user,
            MockHttpServletRequestBuilder request
    ) {
        return request.header("Authorization", "Bearer " + user.accessToken());
    }

    private void createChatTables() {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS conversations (
                    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                    user1_id BIGINT NOT NULL,
                    user2_id BIGINT NOT NULL,
                    last_message_at TIMESTAMP NULL,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT uq_chat_test_pair UNIQUE (user1_id, user2_id),
                    CONSTRAINT ck_chat_test_user_order CHECK (user1_id < user2_id),
                    FOREIGN KEY (user1_id) REFERENCES users(id),
                    FOREIGN KEY (user2_id) REFERENCES users(id)
                )
                """);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS messages (
                    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
                    conversation_id BIGINT NOT NULL,
                    sender_id BIGINT NOT NULL,
                    content VARCHAR(1000) NOT NULL,
                    product_id BIGINT NULL,
                    order_id BIGINT NULL,
                    is_read BOOLEAN NOT NULL DEFAULT FALSE,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE,
                    FOREIGN KEY (sender_id) REFERENCES users(id)
                )
                """);
    }

    private record RegisteredUser(long id, String email, String fullName, String accessToken) {
    }
}
