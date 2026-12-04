
package com.hello.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hello.entity.Conversation;
import com.hello.entity.User;

public interface ConversationRepository
        extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByUserOneAndUserTwo(
            User userOne, User userTwo);

    List<Conversation> findByUserOneOrUserTwo(
            User userOne, User userTwo);

    @Query("""
        SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END
        FROM Conversation c
        WHERE c.id = :conversationId
        AND (
            c.userOne.phoneNumber = :phoneNumber
            OR c.userTwo.phoneNumber = :phoneNumber
        )
    """)
    boolean isParticipant(
            @Param("conversationId") Long conversationId,
            @Param("phoneNumber") String phoneNumber);
}
