
package com.hello.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hello.entity.Conversation;
import com.hello.entity.User;
import com.hello.repository.ConversationRepository;
import com.hello.repository.UserRepository;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;

    public ConversationService(
            ConversationRepository conversationRepository,
            UserRepository userRepository) {

        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Conversation getOrCreateConversation(
            String firstPhoneNumber,
            String secondPhoneNumber) {

        User firstUser = userRepository
                .findByPhoneNumber(firstPhoneNumber)
                .orElseThrow(() ->
                        new RuntimeException("First user not found"));

        User secondUser = userRepository
                .findByPhoneNumber(secondPhoneNumber)
                .orElseThrow(() ->
                        new RuntimeException("Second user not found"));

        if (firstUser.getId().equals(secondUser.getId())) {
            throw new IllegalArgumentException(
                    "You cannot create a conversation with yourself");
        }

        Optional<Conversation> existingConversation =
                conversationRepository.findByUserOneAndUserTwo(
                        firstUser, secondUser);

        if (existingConversation.isEmpty()) {
            existingConversation =
                    conversationRepository.findByUserOneAndUserTwo(
                            secondUser, firstUser);
        }

        if (existingConversation.isPresent()) {
            return existingConversation.get();
        }

        Conversation conversation = new Conversation();
        conversation.setUserOne(firstUser);
        conversation.setUserTwo(secondUser);

        return conversationRepository.save(conversation);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getUserConversations(
            String phoneNumber) {

        User user = userRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        List<Conversation> conversations =
                conversationRepository.findByUserOneOrUserTwo(user, user);

        return conversations.stream()
                .map(conversation -> {

                    User otherUser =
                            conversation.getUserOne().getId().equals(user.getId())
                                    ? conversation.getUserTwo()
                                    : conversation.getUserOne();

                    return Map.<String, Object>of(
                            "conversationId", conversation.getId(),
                            "userOne", conversation.getUserOne().getPhoneNumber(),
                            "userTwo", conversation.getUserTwo().getPhoneNumber(),
                            "otherUserName", otherUser.getName(),
                            "otherUserPhone", otherUser.getPhoneNumber(),
                            "otherUserProfilePicture",
                                    otherUser.getProfilePicture() == null
                                            ? ""
                                            : otherUser.getProfilePicture(),
                            "otherUserOnline", otherUser.isOnline()
                    );
                })
                .toList();
    }
}
