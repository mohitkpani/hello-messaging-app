package com.hello.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hello.entity.OtpVerification;

public interface OtpRepository extends JpaRepository<OtpVerification, Long> {

    // Existing mobile OTP methods
    Optional<OtpVerification> findTopByPhoneNumberOrderByCreatedAtDesc(
            String phoneNumber);

    long countByPhoneNumberAndCreatedAtAfter(
            String phoneNumber,
            LocalDateTime createdAt);

    // New email OTP methods
    Optional<OtpVerification> findTopByEmailAndPurposeOrderByCreatedAtDesc(
            String email,
            String purpose);

    long countByEmailAndPurposeAndCreatedAtAfter(
            String email,
            String purpose,
            LocalDateTime createdAt);
}