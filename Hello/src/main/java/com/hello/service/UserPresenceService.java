
package com.hello.service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.hello.entity.User;
import com.hello.repository.UserRepository;

@Service
public class UserPresenceService {

    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private final ConcurrentHashMap<String, Set<String>> activeSessions =
            new ConcurrentHashMap<>();

    public UserPresenceService(
            UserRepository userRepository,
            SimpMessagingTemplate messagingTemplate) {

        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
    }

    public void userConnected(String phoneNumber, String sessionId) {

        Set<String> sessions = activeSessions.computeIfAbsent(
                phoneNumber,
                key -> ConcurrentHashMap.newKeySet()
        );

        boolean wasOffline = sessions.isEmpty();

        sessions.add(sessionId);

        if (wasOffline) {

            userRepository.findByPhoneNumber(phoneNumber)
                    .ifPresent(user -> {

                        user.setOnline(true);
                        userRepository.save(user);

                        broadcastPresence(user, true);
                    });
        }
    }

    public void userDisconnected(String phoneNumber, String sessionId) {

        Set<String> sessions = activeSessions.get(phoneNumber);

        if (sessions == null) {
            return;
        }

        sessions.remove(sessionId);

        if (sessions.isEmpty()) {

            activeSessions.remove(phoneNumber, sessions);

            userRepository.findByPhoneNumber(phoneNumber)
                    .ifPresent(user -> {

                        user.setOnline(false);
                        user.setLastSeen(LocalDateTime.now());

                        userRepository.save(user);

                        broadcastPresence(user, false);
                    });
        }
    }

    private void broadcastPresence(User user, boolean online) {

        Map<String, Object> response = new java.util.HashMap<>();

        response.put("phoneNumber", user.getPhoneNumber());
        response.put("online", online);
        response.put("lastSeen", user.getLastSeen());

        messagingTemplate.convertAndSend(
                "/topic/presence/" + user.getPhoneNumber(),
                (Object) response
        );
    }
    
 // Reset stale online statuses when the application starts
    @EventListener(ApplicationReadyEvent.class)
    public void resetOnlineUsersOnStartup() {

        LocalDateTime now = LocalDateTime.now();

        userRepository.findAll().forEach(user -> {

            if (user.isOnline()) {

                user.setOnline(false);
                user.setLastSeen(now);
            }
        });

        userRepository.flush();

        System.out.println(
                "PRESENCE: Reset stale online statuses after startup");
    }
}
