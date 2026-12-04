
package com.hello.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hello.entity.Notification;
import com.hello.entity.User;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // Get all notifications for a user, newest first
    List<Notification> findByRecipientOrderByCreatedAtDesc(User recipient);

    // Get unread notifications for a user
    List<Notification> findByRecipientAndIsReadFalseOrderByCreatedAtDesc(
            User recipient);

    // Count unread notifications
    long countByRecipientAndIsReadFalse(User recipient);
}
