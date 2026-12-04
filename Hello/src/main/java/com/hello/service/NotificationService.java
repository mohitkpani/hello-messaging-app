
package com.hello.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hello.entity.Message;
import com.hello.entity.Notification;
import com.hello.entity.User;
import com.hello.repository.NotificationRepository;
import com.hello.repository.UserRepository;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final WebSocketMessageService webSocketMessageService;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            WebSocketMessageService webSocketMessageService) {

        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.webSocketMessageService = webSocketMessageService;
    }

    // Create and broadcast a notification for the receiver
    @Transactional
    public Notification createMessageNotification(
            Message message, User recipient) {

        Notification notification = new Notification();

        notification.setRecipient(recipient);
        notification.setSender(message.getSender());
        notification.setConversationId(message.getConversation().getId());
        notification.setMessageId(message.getId());
        notification.setType("NEW_MESSAGE");

        String content = message.getContent();

        if (content == null || content.isBlank()) {
            content = "Sent you an attachment";
        }

        if (content.length() > 200) {
            content = content.substring(0, 200);
        }

        notification.setContent(content);
        notification.setRead(false);

        // Save notification in PostgreSQL
        Notification saved =
                notificationRepository.save(notification);

        // Build notification response
        Map<String, Object> response =
                buildNotificationResponse(saved);

        // Send notification to recipient through WebSocket
        webSocketMessageService.broadcastNotification(
                recipient.getPhoneNumber(),
                response
        );

        return saved;
    }

    // Get all notifications for the logged-in user
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getNotifications(
            String phoneNumber) {

        User recipient = getUser(phoneNumber);

        return notificationRepository
                .findByRecipientOrderByCreatedAtDesc(recipient)
                .stream()
                .map(this::buildNotificationResponse)
                .toList();
    }

    // Get unread notification count
    @Transactional(readOnly = true)
    public long getUnreadCount(String phoneNumber) {

        User recipient = getUser(phoneNumber);

        return notificationRepository
                .countByRecipientAndIsReadFalse(recipient);
    }

    // Mark a notification as read
    @Transactional
    public Map<String, Object> markAsRead(
            Long notificationId, String phoneNumber) {

        User recipient = getUser(phoneNumber);

        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found"));

        if (!notification.getRecipient().getId()
                .equals(recipient.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access this notification");
        }

        notification.setRead(true);

        Notification saved =
                notificationRepository.save(notification);

        return buildNotificationResponse(saved);
    }

    // Find user by mobile number
    private User getUser(String phoneNumber) {

        return userRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"));
    }

    // Convert notification entity into a safe API response
    private Map<String, Object> buildNotificationResponse(
            Notification notification) {

        Map<String, Object> response = new HashMap<>();

        response.put("notificationId", notification.getId());
        response.put("senderPhoneNumber",
                notification.getSender().getPhoneNumber());
        response.put("senderName",
                notification.getSender().getName());
        response.put("conversationId",
                notification.getConversationId());
        response.put("messageId", notification.getMessageId());
        response.put("type", notification.getType());
        response.put("content", notification.getContent());
        response.put("read", notification.isRead());
        response.put("createdAt", notification.getCreatedAt());

        return response;
    }
}
