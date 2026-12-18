package com.marketplace.chat.controller;

import com.marketplace.chat.dto.ChatDtos.ConversationId;
import com.marketplace.chat.dto.ChatDtos.ConversationItem;
import com.marketplace.chat.dto.ChatDtos.MessageItem;
import com.marketplace.chat.dto.ChatDtos.MessageList;
import com.marketplace.chat.dto.ChatDtos.SendMessageRequest;
import com.marketplace.chat.dto.ChatDtos.StartConversationRequest;
import com.marketplace.chat.service.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** UC15: chat người mua – người bán. Cần đăng nhập. */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/conversations")
    public ResponseEntity<List<ConversationItem>> list(Authentication authentication) {
        return ResponseEntity.ok(chatService.list(authentication.getName()));
    }

    @PostMapping("/conversations")
    public ResponseEntity<ConversationId> start(
            Authentication authentication, @RequestBody StartConversationRequest request
    ) {
        return ResponseEntity.ok(chatService.start(authentication.getName(), request.userId()));
    }

    @GetMapping("/conversations/{id}/messages")
    public ResponseEntity<MessageList> messages(Authentication authentication, @PathVariable Long id) {
        return ResponseEntity.ok(chatService.messages(authentication.getName(), id));
    }

    @PostMapping("/conversations/{id}/messages")
    public ResponseEntity<MessageItem> send(
            Authentication authentication, @PathVariable Long id, @RequestBody SendMessageRequest request
    ) {
        return ResponseEntity.ok(chatService.send(authentication.getName(), id, request.content(), request.productId()));
    }
}
