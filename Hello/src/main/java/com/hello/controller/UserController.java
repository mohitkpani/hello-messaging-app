
package com.hello.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

import com.hello.dto.UpdateProfileRequest;
import com.hello.dto.UserSearchResponse;
import com.hello.entity.User;
import com.hello.repository.UserRepository;
import com.hello.service.SupabaseStorageService;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private static final long MAX_PROFILE_SIZE = 5L * 1024 * 1024;

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    private final UserRepository userRepository;
    private final SupabaseStorageService storageService;

    public UserController(
            UserRepository userRepository,
            SupabaseStorageService storageService) {

        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    // Check whether a phone number is registered
    @GetMapping("/check")
    public ResponseEntity<?> checkUser(
            @RequestParam String phoneNumber) {

        return userRepository.findByPhoneNumber(phoneNumber)
                .map(user -> ResponseEntity.ok(
                        Map.of(
                                "registered", true,
                                "message", "Welcome back!"
                        )
                ))
                .orElse(ResponseEntity.ok(
                        Map.of(
                                "registered", false,
                                "message", "New user. Please complete your profile."
                        )
                ));
    }

    // Get logged-in user's profile
    @GetMapping("/me")
    public ResponseEntity<?> getMyProfile(
            Authentication authentication) {

        String phoneNumber = authentication.getName();

        return userRepository.findByPhoneNumber(phoneNumber)
                .map(user -> ResponseEntity.ok(
                        buildProfileResponse(user)
                ))
                .orElse(ResponseEntity.notFound().build());
    }

    // Update profile details without overwriting the photo
    @PutMapping("/me")
    public ResponseEntity<?> updateMyProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication) {

        String phoneNumber = authentication.getName();

        return userRepository.findByPhoneNumber(phoneNumber)
                .map(user -> {

                    user.setName(request.getName().trim());
                    user.setAbout(request.getAbout());

                    User updatedUser = userRepository.save(user);

                    return ResponseEntity.ok(
                            buildProfileResponse(updatedUser)
                    );
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // Upload profile picture to Supabase
    @PostMapping(
            value = "/me/profile-picture",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadProfilePicture(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) throws Exception {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select an image"
            );
        }

        if (file.getSize() > MAX_PROFILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Profile picture cannot exceed 5 MB"
            );
        }

        String contentType = file.getContentType();

        if (contentType == null ||
                !ALLOWED_IMAGE_TYPES.contains(contentType)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only JPEG, PNG and WebP images are allowed"
            );
        }

        String phoneNumber = authentication.getName();

        User user = userRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        String oldPicture = user.getProfilePicture();

        // Upload using the phone-number-based storage path
        String storagePath = storageService.uploadProfilePicture(
                file,
                phoneNumber
        );

        user.setProfilePicture(storagePath);
        User updatedUser = userRepository.save(user);

        // Delete previous Supabase image after saving the new path
        if (oldPicture != null
                && !oldPicture.isBlank()
                && !oldPicture.startsWith("http")
                && !oldPicture.equals(storagePath)) {

            try {
                storageService.deleteFile(oldPicture);
            } catch (Exception exception) {
                // The new profile picture remains saved.
            }
        }

        String signedUrl =
                storageService.createSignedUrl(storagePath);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Profile picture uploaded successfully");
        response.put("profilePicture", signedUrl);

        return ResponseEntity.ok(response);
    }

    // Search user by phone number
    @GetMapping("/search")
    public ResponseEntity<?> searchUser(
            @RequestParam String phoneNumber) {

        return userRepository.findByPhoneNumber(phoneNumber)
                .map(user -> {

                    String picture = user.getProfilePicture();

                    if (picture != null && !picture.isBlank()
                            && !picture.startsWith("http")) {
                        picture = storageService.createSignedUrl(picture);
                    }

                    return ResponseEntity.ok(
                            new UserSearchResponse(
                                    user.getId(),
                                    user.getName(),
                                    user.getPhoneNumber(),
                                    picture
                            )
                    );
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // Get user's online status and last seen
    @GetMapping("/{phoneNumber}/presence")
    public ResponseEntity<?> getUserPresence(
            @PathVariable String phoneNumber) {

        return userRepository.findByPhoneNumber(phoneNumber)
                .map(user -> {

                    Map<String, Object> response =
                            new LinkedHashMap<>();

                    response.put("phoneNumber", user.getPhoneNumber());
                    response.put("online", user.isOnline());
                    response.put("lastSeen", user.getLastSeen());

                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // Build safe profile response with a temporary image URL
    private Map<String, Object> buildProfileResponse(User user) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", user.getId());
        response.put("name", user.getName());
        response.put("email", user.getEmail());
        response.put("phoneNumber", user.getPhoneNumber());

        String picture = user.getProfilePicture();

        if (picture != null && !picture.isBlank()
                && !picture.startsWith("http")) {
            picture = storageService.createSignedUrl(picture);
        }

        response.put("profilePicture", picture);
        response.put("about", user.getAbout());
        response.put("online", user.isOnline());
        response.put("lastSeen", user.getLastSeen());
        response.put("createdAt", user.getCreatedAt());

        return response;
    }
}
