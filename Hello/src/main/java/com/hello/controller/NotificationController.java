
package com.hello.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.hello.service.NotificationService;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    // Get all notifications
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getNotifications(
            Authentication authentication) {

        String phoneNumber = authentication.getName();

        return ResponseEntity.ok(
                notificationService.getNotifications(phoneNumber)
        );
    }

    // Get unread notification count
    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Object>> getUnreadCount(
            Authentication authentication) {

        String phoneNumber = authentication.getName();

        long count = notificationService.getUnreadCount(phoneNumber);

        return ResponseEntity.ok(
                Map.of("unreadCount", count)
        );
    }

    // Mark notification as read
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Map<String, Object>> markAsRead(
            @PathVariable Long notificationId,
            Authentication authentication) {

        String phoneNumber = authentication.getName();

        return ResponseEntity.ok(
                notificationService.markAsRead(
                        notificationId, phoneNumber)
        );
    }
}
