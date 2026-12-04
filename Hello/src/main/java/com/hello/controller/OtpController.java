package com.hello.controller;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hello.entity.OtpVerification;
import com.hello.entity.User;
import com.hello.repository.OtpRepository;
import com.hello.repository.UserRepository;
import com.hello.security.JwtService;
import com.hello.service.EmailService;

@RestController
@RequestMapping("/api/auth")
public class OtpController {

    private static final String REGISTER = "REGISTER";
    private static final String LOGIN = "LOGIN";

    private final OtpRepository otpRepository;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    private final SecureRandom random = new SecureRandom();

    public OtpController(
            OtpRepository otpRepository,
            UserRepository userRepository,
            JwtService jwtService,
            PasswordEncoder passwordEncoder,
            EmailService emailService) {

        this.otpRepository = otpRepository;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    // STEP 1: Send registration OTP
    @PostMapping("/register/send-otp")
    public ResponseEntity<?> sendRegistrationOtp(
            @RequestParam String name,
            @RequestParam String phoneNumber,
            @RequestParam String email) {

        name = name == null ? "" : name.trim();
        phoneNumber = phoneNumber == null ? "" : phoneNumber.trim();
        email = email == null ? "" : email.trim().toLowerCase();

        if (name.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Please enter your name.");
        }

        if (!phoneNumber.matches("[0-9]{10}")) {
            return ResponseEntity.badRequest()
                    .body("Please enter a valid 10-digit mobile number.");
        }

        if (!isValidEmail(email)) {
            return ResponseEntity.badRequest()
                    .body("Please enter a valid email address.");
        }

        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            return ResponseEntity.badRequest()
                    .body("This mobile number is already registered.");
        }

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest()
                    .body("This email address is already registered.");
        }

        return sendOtp(phoneNumber, email, REGISTER);
    }

    // STEP 2: Verify registration OTP
    @PostMapping("/register/verify-otp")
    @Transactional
    public ResponseEntity<?> verifyRegistrationOtp(
            @RequestParam String email,
            @RequestParam String otp) {

        email = email == null ? "" : email.trim().toLowerCase();

        if (!isValidEmail(email) || !isValidOtp(otp)) {
            return ResponseEntity.badRequest()
                    .body("Please enter a valid email and 6-digit OTP.");
        }

        var result = findValidOtp(email, REGISTER, otp);

        if (result.response() != null) {
            return result.response();
        }

        OtpVerification savedOtp = result.otp();
        savedOtp.setVerified(true);

        otpRepository.save(savedOtp);

        return ResponseEntity.ok(Map.of(
                "message", "Email verified successfully. Complete your registration.",
                "verified", true
        ));
    }

    // STEP 3: Complete registration
    @PostMapping("/register/complete")
    @Transactional
    public ResponseEntity<?> completeRegistration(
            @RequestParam String name,
            @RequestParam String phoneNumber,
            @RequestParam String email) {

        name = name == null ? "" : name.trim();
        phoneNumber = phoneNumber == null ? "" : phoneNumber.trim();
        email = email == null ? "" : email.trim().toLowerCase();

        if (name.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Please enter your name.");
        }

        if (!phoneNumber.matches("[0-9]{10}") || !isValidEmail(email)) {
            return ResponseEntity.badRequest()
                    .body("Please enter valid registration details.");
        }

        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            return ResponseEntity.badRequest()
                    .body("This mobile number is already registered.");
        }

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest()
                    .body("This email address is already registered.");
        }

        var verification = otpRepository
                .findTopByEmailAndPurposeOrderByCreatedAtDesc(email, REGISTER);

        if (verification.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body("Please request and verify your registration OTP.");
        }

        OtpVerification savedOtp = verification.get();

        if (!savedOtp.isVerified()
                || savedOtp.isConsumed()
                || !savedOtp.getPhoneNumber().equals(phoneNumber)
                || !savedOtp.getExpiresAt().isAfter(LocalDateTime.now())) {

            return ResponseEntity.badRequest()
                    .body("OTP verification is invalid or expired. Please verify again.");
        }

        User user = new User();

        user.setName(name);
        user.setPhoneNumber(phoneNumber);
        user.setEmail(email);
        user.setEmailVerified(true);

        User savedUser = userRepository.save(user);

        savedOtp.setConsumed(true);
        otpRepository.save(savedOtp);

        String token = jwtService.generateToken(phoneNumber);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "HELLO account created successfully!",
                "userId", savedUser.getId(),
                "name", savedUser.getName(),
                "phoneNumber", savedUser.getPhoneNumber(),
                "email", savedUser.getEmail(),
                "token", token
        ));
    }

    // STEP 4: Send login OTP
    @PostMapping("/login/send-otp")
    public ResponseEntity<?> sendLoginOtp(
            @RequestParam String email) {

        email = email == null ? "" : email.trim().toLowerCase();

        if (!isValidEmail(email)) {
            return ResponseEntity.badRequest()
                    .body("Please enter a valid email address.");
        }

        var userOptional = userRepository.findByEmail(email);

        if (userOptional.isEmpty()
                || !userOptional.get().isEmailVerified()) {

            return ResponseEntity.badRequest()
                    .body("No verified account found with this email address.");
        }

        User user = userOptional.get();

        return sendOtp(user.getPhoneNumber(), email, LOGIN);
    }

    // STEP 5: Verify login OTP and generate JWT
    @PostMapping("/login/verify-otp")
    @Transactional
    public ResponseEntity<?> verifyLoginOtp(
            @RequestParam String email,
            @RequestParam String otp) {

        email = email == null ? "" : email.trim().toLowerCase();

        if (!isValidEmail(email) || !isValidOtp(otp)) {
            return ResponseEntity.badRequest()
                    .body("Please enter a valid email and 6-digit OTP.");
        }

        var result = findValidOtp(email, LOGIN, otp);

        if (result.response() != null) {
            return result.response();
        }

        OtpVerification savedOtp = result.otp();

        var userOptional = userRepository.findByEmail(email);

        if (userOptional.isEmpty()
                || !userOptional.get().isEmailVerified()
                || !userOptional.get().getPhoneNumber()
                        .equals(savedOtp.getPhoneNumber())) {

            return ResponseEntity.badRequest()
                    .body("Account verification failed.");
        }

        User user = userOptional.get();

        savedOtp.setVerified(true);
        savedOtp.setConsumed(true);
        otpRepository.save(savedOtp);

        String token = jwtService.generateToken(user.getPhoneNumber());

        return ResponseEntity.ok(Map.of(
                "message", "Login successful!",
                "userId", user.getId(),
                "name", user.getName(),
                "phoneNumber", user.getPhoneNumber(),
                "email", user.getEmail(),
                "token", token
        ));
    }

    // Common OTP generation and email delivery
    private ResponseEntity<?> sendOtp(
            String phoneNumber,
            String email,
            String purpose) {

        LocalDateTime fifteenMinutesAgo =
                LocalDateTime.now().minusMinutes(15);

        long requestCount =
                otpRepository.countByEmailAndPurposeAndCreatedAtAfter(
                        email,
                        purpose,
                        fifteenMinutesAgo
                );

        if (requestCount >= 3) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("OTP request limit exceeded. Try again after 15 minutes.");
        }

        String otp = String.valueOf(
                100000 + random.nextInt(900000)
        );

        OtpVerification verification = new OtpVerification();

        verification.setPhoneNumber(phoneNumber);
        verification.setEmail(email);
        verification.setPurpose(purpose);
        verification.setOtp(passwordEncoder.encode(otp));
        verification.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        verification.setVerified(false);
        verification.setConsumed(false);
        verification.setFailedAttempts(0);

        otpRepository.save(verification);

        // Send OTP through Brevo
        try {
            emailService.sendOtpEmail(email, otp, purpose);
        } catch (Exception e) {
            verification.setConsumed(true);
            otpRepository.save(verification);

            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("Unable to send OTP email. Please try again later.");
        }

        return ResponseEntity.ok(Map.of(
                "message", "OTP sent successfully to your email address.",
                "expiresInMinutes", 5
        ));
    }

    // Common OTP validation
    private OtpResult findValidOtp(
            String email,
            String purpose,
            String enteredOtp) {

        var verification = otpRepository
                .findTopByEmailAndPurposeOrderByCreatedAtDesc(email, purpose);

        if (verification.isEmpty()) {
            return new OtpResult(null, ResponseEntity.badRequest()
                    .body("No OTP found. Please request a new OTP."));
        }

        OtpVerification savedOtp = verification.get();

        if (savedOtp.isConsumed()) {
            return new OtpResult(null, ResponseEntity.badRequest()
                    .body("This OTP has already been used."));
        }

        if (!savedOtp.getExpiresAt().isAfter(LocalDateTime.now())) {
            return new OtpResult(null, ResponseEntity.badRequest()
                    .body("OTP expired. Please request a new OTP."));
        }

        if (savedOtp.getFailedAttempts() >= 5) {
            return new OtpResult(null, ResponseEntity.badRequest()
                    .body("Maximum OTP attempts exceeded. Request a new OTP."));
        }

        if (!passwordEncoder.matches(enteredOtp, savedOtp.getOtp())) {

            savedOtp.setFailedAttempts(
                    savedOtp.getFailedAttempts() + 1
            );

            otpRepository.save(savedOtp);

            return new OtpResult(null, ResponseEntity.badRequest()
                    .body("Invalid OTP. Attempts remaining: "
                            + (5 - savedOtp.getFailedAttempts())));
        }

        return new OtpResult(savedOtp, null);
    }

    private boolean isValidEmail(String email) {
        return email != null
                && email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    private boolean isValidOtp(String otp) {
        return otp != null && otp.matches("[0-9]{6}");
    }

    private record OtpResult(
            OtpVerification otp,
            ResponseEntity<?> response) {
    }
}