
package com.hello.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hello.entity.Message;
import com.hello.entity.MessageAttachment;

public interface MessageAttachmentRepository
        extends JpaRepository<MessageAttachment, Long> {

    List<MessageAttachment> findByMessageOrderByUploadedAtAsc(
            Message message
    );

    List<MessageAttachment> findByMessageId(Long messageId);

    boolean existsByStoragePath(String storagePath);
}
