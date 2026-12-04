
package com.hello.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.hello.entity.Conversation;
import com.hello.entity.Message;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByConversationOrderBySentAtAsc(
            Conversation conversation);

    Page<Message> findByConversationOrderBySentAtDesc(
            Conversation conversation,
            Pageable pageable);

    // Search messages inside a conversation
    Page<Message> findByConversationAndContentContainingIgnoreCaseAndDeletedForEveryoneFalseOrderBySentAtDesc(
            Conversation conversation,
            String keyword,
            Pageable pageable);
}
