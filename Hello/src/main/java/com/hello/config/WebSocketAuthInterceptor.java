
package com.hello.config;

import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.hello.repository.ConversationRepository;
import com.hello.security.JwtService;

@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final ConversationRepository conversationRepository;

    public WebSocketAuthInterceptor(
            JwtService jwtService,
            ConversationRepository conversationRepository) {

        this.jwtService = jwtService;
        this.conversationRepository = conversationRepository;
    }

    @Override
    public Message<?> preSend(
            Message<?> message,
            MessageChannel channel) {

        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(
                        message, StompHeaderAccessor.class);

        if (accessor == null) {
            return message;
        }

        // Authenticate WebSocket connection
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {

            String authorization =
                    accessor.getFirstNativeHeader("Authorization");

            if (authorization == null ||
                    !authorization.startsWith("Bearer ")) {

                throw new IllegalArgumentException(
                        "Missing or invalid JWT token");
            }

            String token = authorization.substring(7);

            if (!jwtService.isTokenValid(token)) {

                throw new IllegalArgumentException(
                        "Invalid or expired JWT token");
            }

            String phoneNumber =
                    jwtService.extractPhoneNumber(token);

            accessor.setUser(new Principal() {
                @Override
                public String getName() {
                    return phoneNumber;
                }
            });
        }

        // Authorize subscriptions
        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {

            Principal user = accessor.getUser();

            if (user == null) {
                throw new IllegalArgumentException(
                        "User is not authenticated");
            }

            String destination = accessor.getDestination();

            if (destination == null) {
                throw new IllegalArgumentException(
                        "Invalid subscription destination");
            }

            // Conversation and typing subscriptions
            Pattern conversationPattern = Pattern.compile(
                    "^/topic/conversation/([0-9]+)(/typing)?$");

            Matcher conversationMatcher =
                    conversationPattern.matcher(destination);

            if (conversationMatcher.matches()) {

                Long conversationId =
                        Long.valueOf(conversationMatcher.group(1));

                boolean isParticipant =
                        conversationRepository.isParticipant(
                                conversationId,
                                user.getName());

                if (!isParticipant) {
                    throw new IllegalArgumentException(
                            "You are not allowed to access this conversation");
                }
            }

            // Presence subscriptions
            else if (destination.matches(
                    "^/topic/presence/[0-9]{10}$")) {

                // Any authenticated user can view presence.
            }

            // Notification subscriptions
            else if (destination.matches(
                    "^/topic/notifications/[0-9]{10}$")) {

                String subscribedPhoneNumber =
                        destination.substring(
                                "/topic/notifications/".length());

                // Users can subscribe only to their own notifications.
                if (!user.getName().equals(subscribedPhoneNumber)) {

                    throw new IllegalArgumentException(
                            "You are not allowed to access these notifications");
                }
            }

            else {
                throw new IllegalArgumentException(
                        "Invalid subscription destination");
            }
        }

        return message;
    }
}
