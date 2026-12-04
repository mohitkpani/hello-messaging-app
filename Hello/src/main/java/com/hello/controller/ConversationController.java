
package com.hello.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.hello.entity.Conversation;
import com.hello.service.ConversationService;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(
            ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    // Start a new chat or return an existing chat
    @PostMapping("/start")
    public ResponseEntity<?> startConversation(
            @RequestParam String phoneNumber,
            Authentication authentication) {

        String currentUserPhone = authentication.getName();

        try {
            Conversation conversation =
                    conversationService.getOrCreateConversation(
                            currentUserPhone, phoneNumber);

            return ResponseEntity.ok(
                    Map.of(
                            "message", "Conversation ready",
                            "conversationId", conversation.getId(),
                            "userOne", conversation.getUserOne().getPhoneNumber(),
                            "userTwo", conversation.getUserTwo().getPhoneNumber()
                    )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));

        } catch (RuntimeException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // Get all conversations of logged-in user
    @GetMapping
    public ResponseEntity<?> getMyConversations(
        Authentication authentication) {

    String currentUserPhone = authentication.getName();

    return ResponseEntity.ok(
            conversationService.getUserConversations(currentUserPhone)
    );
}

}
