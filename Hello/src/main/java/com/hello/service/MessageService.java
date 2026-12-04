
package com.hello.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hello.entity.Attachment;
import com.hello.entity.Conversation;
import com.hello.entity.Message;
import com.hello.entity.MessageStatus;
import com.hello.entity.User;
import com.hello.repository.AttachmentRepository;
import com.hello.repository.ConversationRepository;
import com.hello.repository.MessageRepository;
import com.hello.repository.UserRepository;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final AttachmentRepository attachmentRepository;
    private final WebSocketMessageService webSocketMessageService;
    private final NotificationService notificationService;

    public MessageService(
            MessageRepository messageRepository,
            ConversationRepository conversationRepository,
            UserRepository userRepository,
            AttachmentRepository attachmentRepository,
            WebSocketMessageService webSocketMessageService,
            NotificationService notificationService) {

        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.attachmentRepository = attachmentRepository;
        this.webSocketMessageService = webSocketMessageService;
        this.notificationService = notificationService;
    }

    // ==========================================
    // 1. SEND MESSAGE OR REPLY
    // ==========================================

    @Transactional
    public Map<String, Object> sendMessage(
            Long conversationId,
            String senderPhone,
            String content,
            Long replyToMessageId) {

        Conversation conversation = conversationRepository
                .findById(conversationId)
                .orElseThrow(() ->
                        new RuntimeException("Conversation not found"));

        User sender = userRepository
                .findByPhoneNumber(senderPhone)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        boolean isParticipant =
                conversation.getUserOne().getId().equals(sender.getId())
                || conversation.getUserTwo().getId().equals(sender.getId());

        if (!isParticipant) {
            throw new RuntimeException(
                    "You are not a participant in this conversation");
        }

        if (content == null || content.isBlank()) {
            throw new RuntimeException("Message cannot be empty");
        }

        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setContent(content);

        // Reply validation
        if (replyToMessageId != null) {

            Message originalMessage = messageRepository
                    .findById(replyToMessageId)
                    .orElseThrow(() ->
                            new RuntimeException("Original message not found"));

            if (!originalMessage.getConversation().getId()
                    .equals(conversationId)) {

                throw new RuntimeException(
                        "Cannot reply to a message from another conversation");
            }

            message.setReplyToMessage(originalMessage);
        }

        Message savedMessage = messageRepository.save(message);

        // Identify recipient
        User recipient;

        if (conversation.getUserOne().getId().equals(sender.getId())) {
            recipient = conversation.getUserTwo();
        } else {
            recipient = conversation.getUserOne();
        }

        // Create notification
        notificationService.createMessageNotification(
                savedMessage,
                recipient
        );

        // Build response
        Map<String, Object> response = new HashMap<>();

        response.put("messageId", savedMessage.getId());
        response.put("conversationId", conversationId);
        response.put("sender", senderPhone);
        response.put("senderName", sender.getName());
        response.put("content", savedMessage.getContent());

        response.put("replyToMessageId",
                savedMessage.getReplyToMessage() != null
                        ? savedMessage.getReplyToMessage().getId()
                        : null);

        response.put("status", savedMessage.getStatus());
        response.put("sentAt", savedMessage.getSentAt());
        response.put("deletedForEveryone",
                savedMessage.isDeletedForEveryone());

        response.put("attachments", List.of());

        return response;
    }

    // ==========================================
    // 2. GET ALL MESSAGES (EXISTING API)
    // ==========================================

    @Transactional
    public List<Map<String, Object>> getMessages(
            Long conversationId,
            String currentUserPhone) {

        Conversation conversation = getConversation(conversationId);

        User user = getUser(currentUserPhone);

        validateParticipant(conversation, user);

        List<Message> messages =
                messageRepository.findByConversationOrderBySentAtAsc(conversation);

        // Existing delivery fallback
        updateDeliveryStatus(messages, user, conversationId, currentUserPhone);

        return messages.stream()
                .map(this::buildMessageResponse)
                .toList();
    }

    // ==========================================
    // 3. GET PAGINATED MESSAGES
    // ==========================================

    @Transactional
    public Map<String, Object> getMessagesPaginated(
            Long conversationId,
            String currentUserPhone,
            int page,
            int size) {

    	// Validate pagination
    	if (page < 0) {
    	    throw new ResponseStatusException(
    	            HttpStatus.BAD_REQUEST,
    	            "Page number cannot be negative"
    	    );
    	}

    	if (size < 1 || size > 50) {
    	    throw new ResponseStatusException(
    	            HttpStatus.BAD_REQUEST,
    	            "Page size must be between 1 and 50"
    	    );
    	}

        Conversation conversation = getConversation(conversationId);

        User user = getUser(currentUserPhone);

        validateParticipant(conversation, user);

        // Fetch newest messages first
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("sentAt"),
                        Sort.Order.desc("id")
                )
        );

        Page<Message> messagePage =
                messageRepository.findByConversationOrderBySentAtDesc(
                        conversation,
                        pageable
                );

        List<Message> messages =
                new ArrayList<>(messagePage.getContent());

        // Update delivery status
        updateDeliveryStatus(
                messages,
                user,
                conversationId,
                currentUserPhone
        );

        // Display messages oldest to newest within this page
        messages.sort(
                Comparator.comparing(Message::getSentAt)
                        .thenComparing(Message::getId)
        );

        List<Map<String, Object>> messageResponses = messages.stream()
                .map(this::buildMessageResponse)
                .toList();

        // Pagination metadata
        Map<String, Object> response = new HashMap<>();

        response.put("messages", messageResponses);
        response.put("currentPage", messagePage.getNumber());
        response.put("pageSize", messagePage.getSize());
        response.put("totalMessages", messagePage.getTotalElements());
        response.put("totalPages", messagePage.getTotalPages());
        response.put("hasNext", messagePage.hasNext());
        response.put("hasPrevious", messagePage.hasPrevious());

        return response;
    }
    

@Transactional(readOnly = true)
public Map<String, Object> searchMessages(
        Long conversationId,
        String currentUserPhone,
        String keyword,
        int page,
        int size) {

    // Validate keyword
    if (keyword == null || keyword.isBlank()) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Search keyword cannot be empty"
        );
    }

    // Validate pagination
    if (page < 0) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Page number cannot be negative"
        );
    }

    if (size < 1 || size > 50) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Page size must be between 1 and 50"
        );
    }

    // Verify conversation and logged-in user
    Conversation conversation = getConversation(conversationId);
    User user = getUser(currentUserPhone);

    validateParticipant(conversation, user);

    // Create pagination
    Pageable pageable = PageRequest.of(
            page,
            size,
            Sort.by(
                    Sort.Order.desc("sentAt"),
                    Sort.Order.desc("id")
            )
    );

    // Search messages
    Page<Message> messagePage =
            messageRepository
                    .findByConversationAndContentContainingIgnoreCaseAndDeletedForEveryoneFalseOrderBySentAtDesc(
                            conversation,
                            keyword.trim(),
                            pageable
                    );

    // Convert messages into API responses
    List<Map<String, Object>> messageResponses =
            messagePage.getContent()
                    .stream()
                    .map(this::buildMessageResponse)
                    .toList();

    // Prepare response
    Map<String, Object> response = new HashMap<>();

    response.put("keyword", keyword.trim());
    response.put("messages", messageResponses);
    response.put("currentPage", messagePage.getNumber());
    response.put("pageSize", messagePage.getSize());
    response.put("totalMessages", messagePage.getTotalElements());
    response.put("totalPages", messagePage.getTotalPages());
    response.put("hasNext", messagePage.hasNext());
    response.put("hasPrevious", messagePage.hasPrevious());

    return response;
}


    // ==========================================
    // 4. BUILD MESSAGE RESPONSE
    // ==========================================

    private Map<String, Object> buildMessageResponse(Message message) {

        Map<String, Object> result = new HashMap<>();

        result.put("messageId", message.getId());
        result.put("conversationId",
                message.getConversation().getId());

        result.put("sender",
                message.getSender().getPhoneNumber());

        result.put("senderName",
                message.getSender().getName());

        result.put("content", message.getContent());
        result.put("status", message.getStatus());
        result.put("sentAt", message.getSentAt());

        result.put("deletedForEveryone",
                message.isDeletedForEveryone());

        // Attachments
        List<Map<String, Object>> attachments;

        if (message.isDeletedForEveryone()) {
            attachments = List.of();
        } else {
            attachments = attachmentRepository
                    .findByMessageOrderByUploadedAtAsc(message)
                    .stream()
                    .map(this::buildAttachmentResponse)
                    .toList();
        }

        result.put("attachments", attachments);

        // Reply information
        if (message.getReplyToMessage() != null) {

            Message original = message.getReplyToMessage();

            Map<String, Object> replyTo = new HashMap<>();

            replyTo.put("messageId", original.getId());

            replyTo.put("sender",
                    original.getSender().getPhoneNumber());

            replyTo.put("senderName",
                    original.getSender().getName());

            replyTo.put("content",
                    original.isDeletedForEveryone()
                            ? "This message was deleted"
                            : original.getContent());

            result.put("replyTo", replyTo);

        } else {
            result.put("replyTo", null);
        }

        return result;
    }

    // ==========================================
    // 5. BUILD ATTACHMENT RESPONSE
    // ==========================================

    private Map<String, Object> buildAttachmentResponse(
            Attachment attachment) {

        Map<String, Object> result = new HashMap<>();

        result.put("attachmentId", attachment.getId());
        result.put("fileName", attachment.getOriginalFilename());
        result.put("contentType", attachment.getContentType());
        result.put("fileSize", attachment.getFileSize());

        return result;
    }

    // ==========================================
    // 6. MARK MESSAGES AS READ
    // ==========================================

    @Transactional
    public String markMessagesAsRead(
            Long conversationId,
            String currentUserPhone) {

        Conversation conversation = getConversation(conversationId);

        User user = getUser(currentUserPhone);

        validateParticipant(conversation, user);

        List<Message> messages =
                messageRepository.findByConversationOrderBySentAtAsc(conversation);

        for (Message message : messages) {

            boolean receivedByCurrentUser =
                    !message.getSender().getId().equals(user.getId());

            if (receivedByCurrentUser
                    && message.getStatus() != MessageStatus.READ) {

                message.setStatus(MessageStatus.READ);

                webSocketMessageService.broadcastStatusUpdate(
                        conversationId,
                        message.getId(),
                        "READ",
                        currentUserPhone
                );
            }
        }

        return "Messages marked as READ";
    }

    // ==========================================
    // 7. DELETE MESSAGE FOR EVERYONE
    // ==========================================


@Transactional
public String deleteMessageForEveryone(
        Long messageId,
        String currentUserPhone) {

    Message message = messageRepository
            .findById(messageId)
            .orElseThrow(() ->
                    new RuntimeException("Message not found"));

    User user = getUser(currentUserPhone);

    // Only sender can delete
    if (!message.getSender().getId().equals(user.getId())) {
        throw new RuntimeException(
                "You can only delete your own messages");
    }

    if (message.isDeletedForEveryone()) {
        throw new RuntimeException("Message already deleted");
    }

    Long conversationId = message.getConversation().getId();

    message.setDeletedForEveryone(true);
    message.setContent("This message was deleted");
    message.setReplyToMessage(null);

    messageRepository.save(message);

    // Notify both participants in real time
    Map<String, Object> event = new HashMap<>();
    event.put("type", "MESSAGE_DELETED");
    event.put("messageId", messageId);
    event.put("conversationId", conversationId);
    event.put("deletedForEveryone", true);
    event.put("content", "This message was deleted");

    webSocketMessageService.broadcastMessage(
            conversationId,
            event
    );

    return "Message deleted for everyone successfully";
}

    // ==========================================
    // 8. MARK SINGLE MESSAGE AS DELIVERED
    // ==========================================

    @Transactional
    public void markMessageAsDelivered(
            Long conversationId,
            Long messageId,
            String currentUserPhone) {

        Message message = messageRepository
                .findById(messageId)
                .orElseThrow(() ->
                        new RuntimeException("Message not found"));

        User recipient = getUser(currentUserPhone);

        if (!message.getConversation().getId().equals(conversationId)) {
            throw new RuntimeException(
                    "Message does not belong to this conversation");
        }

        boolean isParticipant =
                conversationRepository.isParticipant(
                        conversationId,
                        currentUserPhone
                );

        if (!isParticipant) {
            throw new RuntimeException(
                    "You are not a participant in this conversation");
        }

        // Sender cannot acknowledge own message
        if (message.getSender().getId().equals(recipient.getId())) {
            throw new RuntimeException(
                    "You cannot acknowledge your own message");
        }

        // Never downgrade READ to DELIVERED
        if (message.getStatus() == MessageStatus.SENT) {

            message.setStatus(MessageStatus.DELIVERED);

            messageRepository.save(message);

            webSocketMessageService.broadcastStatusUpdate(
                    conversationId,
                    messageId,
                    "DELIVERED",
                    currentUserPhone
            );
        }
    }

    // ==========================================
    // 9. UPDATE DELIVERY STATUS
    // ==========================================

    private void updateDeliveryStatus(
            List<Message> messages,
            User currentUser,
            Long conversationId,
            String currentUserPhone) {

        for (Message message : messages) {

            boolean receivedByCurrentUser =
                    !message.getSender().getId()
                            .equals(currentUser.getId());

            if (receivedByCurrentUser
                    && message.getStatus() == MessageStatus.SENT) {

                message.setStatus(MessageStatus.DELIVERED);

                webSocketMessageService.broadcastStatusUpdate(
                        conversationId,
                        message.getId(),
                        "DELIVERED",
                        currentUserPhone
                );
            }
        }
    }

    // ==========================================
    // 10. COMMON VALIDATION METHODS
    // ==========================================

    private Conversation getConversation(Long conversationId) {

        return conversationRepository
                .findById(conversationId)
                .orElseThrow(() ->
                        new RuntimeException("Conversation not found"));
    }

    private User getUser(String phoneNumber) {

        return userRepository
                .findByPhoneNumber(phoneNumber)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));
    }

    private void validateParticipant(
            Conversation conversation,
            User user) {

        boolean isParticipant =
                conversation.getUserOne().getId().equals(user.getId())
                || conversation.getUserTwo().getId().equals(user.getId());

        if (!isParticipant) {
            throw new RuntimeException(
                    "You cannot access this conversation");
        }
    }
}
