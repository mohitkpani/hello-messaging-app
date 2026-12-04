
package com.hello.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.hello.dto.UserSearchResponse;
import com.hello.entity.Contact;
import com.hello.entity.User;
import com.hello.repository.ContactRepository;
import com.hello.repository.UserRepository;
import com.hello.service.SupabaseStorageService;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    private final ContactRepository contactRepository;
    private final UserRepository userRepository;
    private final SupabaseStorageService storageService;

    public ContactController(
            ContactRepository contactRepository,
            UserRepository userRepository,
            SupabaseStorageService storageService) {

        this.contactRepository = contactRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    // ==========================================
    // 1. ADD A CONTACT
    // ==========================================

    @PostMapping("/add")
    public ResponseEntity<?> addContact(
            @RequestParam String phoneNumber,
            Authentication authentication) {

        String ownerPhone = authentication.getName();

        User owner = userRepository.findByPhoneNumber(ownerPhone)
                .orElseThrow();

        User contactUser = userRepository.findByPhoneNumber(phoneNumber)
                .orElse(null);

        if (contactUser == null) {
            return ResponseEntity.notFound().build();
        }

        if (owner.getId().equals(contactUser.getId())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "You cannot add yourself"));
        }

        if (contactRepository.existsByOwnerAndContactUser(
                owner, contactUser)) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Contact already exists"));
        }

        Contact contact = new Contact();
        contact.setOwner(owner);
        contact.setContactUser(contactUser);

        contactRepository.save(contact);

        return ResponseEntity.ok(
                Map.of("message", "Contact added successfully")
        );
    }

    // ==========================================
    // 2. GET ALL CONTACTS
    // ==========================================

    @GetMapping
    public ResponseEntity<?> getContacts(
            Authentication authentication) {

        String ownerPhone = authentication.getName();

        User owner = userRepository.findByPhoneNumber(ownerPhone)
                .orElseThrow();

        List<UserSearchResponse> contacts = contactRepository
                .findByOwnerWithContactUserOrderByCreatedAtDesc(owner)
                .stream()
                .map(contact -> {

                    User contactUser = contact.getContactUser();

                    String profilePicture =
                            contactUser.getProfilePicture();

                    // Generate a signed URL for Supabase profile pictures
                    if (profilePicture != null
                            && !profilePicture.isBlank()
                            && !profilePicture.startsWith("http")) {

                        try {
                            profilePicture =
                                    storageService.createSignedUrl(
                                            profilePicture
                                    );

                        } catch (Exception e) {
                            throw new RuntimeException(
                                    "Unable to generate profile picture URL",
                                    e
                            );
                        }
                    }

                    return new UserSearchResponse(
                            contactUser.getId(),
                            contactUser.getName(),
                            contactUser.getPhoneNumber(),
                            profilePicture
                    );
                })
                .toList();

        return ResponseEntity.ok(contacts);
    }

    // ==========================================
    // 3. REMOVE A CONTACT
    // ==========================================

    @DeleteMapping("/remove")
    public ResponseEntity<?> removeContact(
            @RequestParam String phoneNumber,
            Authentication authentication) {

        String ownerPhone = authentication.getName();

        User owner = userRepository.findByPhoneNumber(ownerPhone)
                .orElseThrow();

        User contactUser = userRepository.findByPhoneNumber(phoneNumber)
                .orElse(null);

        if (contactUser == null) {
            return ResponseEntity.notFound().build();
        }

        Contact contact = contactRepository
                .findByOwnerAndContactUser(owner, contactUser)
                .orElse(null);

        if (contact == null) {
            return ResponseEntity.notFound().build();
        }

        contactRepository.delete(contact);

        return ResponseEntity.ok(
                Map.of("message", "Contact removed successfully")
        );
    }
}
