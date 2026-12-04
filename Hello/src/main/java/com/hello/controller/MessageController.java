
package com.hello.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.hello.service.MessageService;
import com.hello.service.WebSocketMessageService;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService messageService;
    private final WebSocketMessageService webSocketMessageService;

    public MessageController(
            MessageService messageService,
            WebSocketMessageService webSocketMessageService) {

        this.messageService = messageService;
        this.webSocketMessageService = webSocketMessageService;
    }

    // Send a message or reply
    @PostMapping("/{conversationId}")
    public ResponseEntity<?> sendMessage(
            @PathVariable Long conversationId,
            @RequestBody Map<String, Object> request,
            Authentication authentication) {

        String senderPhone = authentication.getName();

        String content = (String) request.get("content");

        Long replyToMessageId = null;

        if (request.get("replyToMessageId") != null) {
            replyToMessageId = Long.valueOf(
                    request.get("replyToMessageId").toString()
            );
        }

        Map<String, Object> message = messageService.sendMessage(
                conversationId,
                senderPhone,
                content,
                replyToMessageId
        );

        // Broadcast the saved message to both participants
        webSocketMessageService.broadcastMessage(
                conversationId,
                message
        );

        return ResponseEntity.ok(message);
    }

    // Get paginated messages
    @GetMapping("/{conversationId}")
    public ResponseEntity<?> getMessages(
            @PathVariable Long conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        String currentUserPhone = authentication.getName();

        return ResponseEntity.ok(
                messageService.getMessagesPaginated(
                        conversationId,
                        currentUserPhone,
                        page,
                        size
                )
        );
    }

    // Mark messages as read
    @PatchMapping("/{conversationId}/read")
    public ResponseEntity<?> markMessagesAsRead(
            @PathVariable Long conversationId,
            Authentication authentication) {

        String currentUserPhone = authentication.getName();

        return ResponseEntity.ok(
                messageService.markMessagesAsRead(
                        conversationId,
                        currentUserPhone
                )
        );
    }

    // Delete message for everyone
    @DeleteMapping("/{messageId}/everyone")
    public ResponseEntity<String> deleteMessageForEveryone(
            @PathVariable Long messageId,
            Authentication authentication) {

        String phoneNumber = authentication.getName();

        String response = messageService.deleteMessageForEveryone(
                messageId,
                phoneNumber
        );

        return ResponseEntity.ok(response);
    }
    

@GetMapping("/{conversationId}/search")
public ResponseEntity<Map<String, Object>> searchMessages(
        @PathVariable Long conversationId,
        @RequestParam String keyword,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        Authentication authentication) {

    Map<String, Object> response = messageService.searchMessages(
            conversationId,
            authentication.getName(),
            keyword,
            page,
            size
    );

    return ResponseEntity.ok(response);
}

}
