
package com.hello.service;

import java.util.HashMap;
import java.util.Map;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class WebSocketMessageService {

    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketMessageService(
            SimpMessagingTemplate messagingTemplate) {

        this.messagingTemplate = messagingTemplate;
    }

    // Broadcast a new message
    public void broadcastMessage(
            Long conversationId,
            Map<String, Object> message) {

        messagingTemplate.convertAndSend(
                "/topic/conversation/" + conversationId,
                (Object) message
        );
    }

    // Broadcast message delivery/read status
    public void broadcastStatusUpdate(
            Long conversationId,
            Long messageId,
            String status,
            String updatedBy) {

        Map<String, Object> response = new HashMap<>();

        response.put("type", "STATUS_UPDATE");
        response.put("conversationId", conversationId);
        response.put("messageId", messageId);
        response.put("status", status);
        response.put("updatedBy", updatedBy);

        messagingTemplate.convertAndSend(
                "/topic/conversation/" + conversationId,
                (Object) response
        );
    }

    // Broadcast a real-time notification to a specific user
    public void broadcastNotification(
            String recipientPhoneNumber,
            Map<String, Object> notification) {

        notification.put("type", "NEW_NOTIFICATION");

        messagingTemplate.convertAndSend(
                "/topic/notifications/" + recipientPhoneNumber,
                (Object) notification
        );
    }
}
