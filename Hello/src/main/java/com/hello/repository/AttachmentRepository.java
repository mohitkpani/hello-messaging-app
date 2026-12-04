
package com.hello.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.hello.entity.Attachment;
import com.hello.entity.Message;

@Repository
public interface AttachmentRepository
        extends JpaRepository<Attachment, Long> {

    List<Attachment> findByMessageOrderByUploadedAtAsc(Message message);
}
