
package com.hello.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.hello.entity.Attachment;
import com.hello.entity.Conversation;
import com.hello.entity.Message;
import com.hello.repository.AttachmentRepository;
import com.hello.repository.ConversationRepository;
import com.hello.repository.MessageRepository;
import com.hello.service.SupabaseStorageService;
import com.hello.service.WebSocketMessageService;

import jakarta.transaction.Transactional;

@RestController
@RequestMapping("/api/attachments")
public class AttachmentController {

    private static final long MAX_FILE_SIZE = 25L * 1024 * 1024;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif",
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "text/plain",
            "video/mp4",
            "video/webm",
            "video/quicktime"
    );

    private final AttachmentRepository attachmentRepository;
    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final SupabaseStorageService storageService;
    private final WebSocketMessageService webSocketMessageService;

    public AttachmentController(
            AttachmentRepository attachmentRepository,
            MessageRepository messageRepository,
            ConversationRepository conversationRepository,
            SupabaseStorageService storageService,
            WebSocketMessageService webSocketMessageService) {

        this.attachmentRepository = attachmentRepository;
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.storageService = storageService;
        this.webSocketMessageService = webSocketMessageService;
    }

    // Upload attachment
    @PostMapping(
            value = "/upload/{messageId}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @Transactional
    public ResponseEntity<?> uploadAttachment(
            @PathVariable Long messageId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) throws Exception {

        String phoneNumber = authentication.getName();

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select a file"
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Maximum file size is 25 MB"
            );
        }

        String contentType = file.getContentType();

        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File type is not allowed"
            );
        }

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Message not found"
                ));

        if (message.isDeletedForEveryone()) {
            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Cannot upload attachment to a deleted message"
            );
        }

        if (!message.getSender().getPhoneNumber().equals(phoneNumber)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only upload attachments to your own messages"
            );
        }

        Conversation conversation = message.getConversation();

        if (!conversationRepository.isParticipant(
                conversation.getId(), phoneNumber)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a participant in this conversation"
            );
        }

        String storagePath = storageService.uploadFile(file, messageId);

        Attachment attachment = new Attachment();
        attachment.setMessage(message);
        attachment.setOriginalFilename(file.getOriginalFilename());
        attachment.setStoragePath(storagePath);
        attachment.setContentType(contentType);
        attachment.setFileSize(file.getSize());

        Attachment saved = attachmentRepository.save(attachment);

        // Prepare attachment metadata for the WebSocket event.
        Map<String, Object> attachmentData = new HashMap<>();
        attachmentData.put("attachmentId", saved.getId());
        attachmentData.put("fileName", saved.getOriginalFilename());
        attachmentData.put("contentType", saved.getContentType());
        attachmentData.put("fileSize", saved.getFileSize());

        Map<String, Object> attachmentEvent = new HashMap<>();
        attachmentEvent.put("type", "ATTACHMENT_UPDATE");
        attachmentEvent.put("conversationId", conversation.getId());
        attachmentEvent.put("messageId", messageId);
        attachmentEvent.put("attachments", List.of(attachmentData));

        // Broadcast only after the database transaction commits.
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        webSocketMessageService.broadcastMessage(
                                conversation.getId(),
                                attachmentEvent
                        );
                    }
                }
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(
                Map.of(
                        "attachmentId", saved.getId(),
                        "messageId", messageId,
                        "fileName", saved.getOriginalFilename(),
                        "storagePath", saved.getStoragePath(),
                        "contentType", saved.getContentType(),
                        "fileSize", saved.getFileSize(),
                        "message", "Attachment uploaded successfully"
                )
        );
    }

    // Download attachment using a temporary signed URL
    @Transactional
    @GetMapping("/{attachmentId}/download")
    public ResponseEntity<?> downloadAttachment(
            @PathVariable Long attachmentId,
            Authentication authentication) {

        String phoneNumber = authentication.getName();

        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Attachment not found"
                ));

        Message message = attachment.getMessage();

        if (message.isDeletedForEveryone()) {
            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "This message was deleted. Attachment is no longer available."
            );
        }

        Conversation conversation = message.getConversation();

        if (!conversationRepository.isParticipant(
                conversation.getId(), phoneNumber)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to access this attachment"
            );
        }

        String signedUrl = storageService.createSignedUrl(
                attachment.getStoragePath()
        );

        return ResponseEntity.ok(
                Map.of(
                        "attachmentId", attachment.getId(),
                        "fileName", attachment.getOriginalFilename(),
                        "contentType", attachment.getContentType(),
                        "signedUrl", signedUrl,
                        "expiresInSeconds", 300
                )
        );
    }
}
