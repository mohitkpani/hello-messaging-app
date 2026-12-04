
package com.hello.controller;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import com.hello.repository.ConversationRepository;
import com.hello.service.MessageService;

@Controller
public class TypingController {

    private static final Logger logger =
            LoggerFactory.getLogger(TypingController.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final ConversationRepository conversationRepository;
    private final MessageService messageService;

    public TypingController(
            SimpMessagingTemplate messagingTemplate,
            ConversationRepository conversationRepository,
            MessageService messageService) {

        this.messagingTemplate = messagingTemplate;
        this.conversationRepository = conversationRepository;
        this.messageService = messageService;
    }

    // Typing indicator
    @MessageMapping("/typing/{conversationId}")
    public void typing(
            @DestinationVariable Long conversationId,
            Map<String, Boolean> request,
            Principal principal) {

        logger.info("Typing event received for conversation: {}",
                conversationId);

        if (principal == null) {
            logger.warn("Typing event rejected: no authenticated user");
            return;
        }

        String phoneNumber = principal.getName();

        boolean isParticipant =
                conversationRepository.isParticipant(
                        conversationId, phoneNumber);

        if (!isParticipant) {
            logger.warn("Unauthorized typing event from: {}", phoneNumber);
            return;
        }

        boolean isTyping =
                Boolean.TRUE.equals(request.get("typing"));

        Map<String, Object> response = new HashMap<>();

        response.put("sender", phoneNumber);
        response.put("typing", isTyping);

        messagingTemplate.convertAndSend(
                "/topic/conversation/" + conversationId + "/typing",
                (Object) response
        );

        logger.info("Typing status broadcast: {} - {}",
                phoneNumber, isTyping);
    }

    // Delivery acknowledgement
    @MessageMapping("/delivered/{conversationId}")
    public void acknowledgeDelivery(
            @DestinationVariable Long conversationId,
            Map<String, Long> request,
            Principal principal) {

        if (principal == null) {
            logger.warn("Delivery acknowledgement rejected: unauthenticated");
            return;
        }

        Long messageId = request.get("messageId");

        if (messageId == null) {
            logger.warn("Delivery acknowledgement rejected: missing message ID");
            return;
        }

        String recipientPhone = principal.getName();

        try {

            messageService.markMessageAsDelivered(
                    conversationId,
                    messageId,
                    recipientPhone
            );

            logger.info(
                    "Message {} delivered to {} in conversation {}",
                    messageId,
                    recipientPhone,
                    conversationId
            );

        } catch (RuntimeException exception) {

            logger.warn(
                    "Delivery acknowledgement rejected: {}",
                    exception.getMessage()
            );
        }
    }
}
