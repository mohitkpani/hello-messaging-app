
package com.hello.config;

import java.security.Principal;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import com.hello.service.UserPresenceService;

@Component
public class WebSocketPresenceListener {

    private final UserPresenceService userPresenceService;

    public WebSocketPresenceListener(
            UserPresenceService userPresenceService) {

        this.userPresenceService = userPresenceService;
    }

    // Detect when a user connects
    @EventListener
    public void handleConnect(SessionConnectedEvent event) {

        StompHeaderAccessor accessor =
                StompHeaderAccessor.wrap(event.getMessage());

        Principal user = event.getUser();

        String sessionId = accessor.getSessionId();

        if (user == null || sessionId == null) {

            System.out.println(
                    "PRESENCE CONNECT: Missing user or session ID");

            return;
        }

        String phoneNumber = user.getName();

        System.out.println(
                "PRESENCE CONNECTED: " + phoneNumber
                + " | Session: " + sessionId);

        userPresenceService.userConnected(
                phoneNumber, sessionId);
    }

    // Detect when a user disconnects
    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {

        StompHeaderAccessor accessor =
                StompHeaderAccessor.wrap(event.getMessage());

        Principal user = event.getUser();

        String sessionId = accessor.getSessionId();

        if (user == null || sessionId == null) {

            System.out.println(
                    "PRESENCE DISCONNECT: Missing user or session ID");

            return;
        }

        String phoneNumber = user.getName();

        System.out.println(
                "PRESENCE DISCONNECTED: " + phoneNumber
                + " | Session: " + sessionId);

        userPresenceService.userDisconnected(
                phoneNumber, sessionId);
    }
}
