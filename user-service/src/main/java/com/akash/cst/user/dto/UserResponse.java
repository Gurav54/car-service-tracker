package com.akash.cst.user.dto;

import java.time.Instant;
import java.util.UUID;

import com.akash.cst.user.domain.Users;

// Outgoing DTO: passwordHash aur active jaan-boojh kar nahi rakhe
public record UserResponse(UUID id, String email, String fullName, String role, Instant createdAt) {

    // Entity -> DTO mapping ek hi jagah. Entity ko DTO ke baare mein pata nahi hona chahiye.
    public static UserResponse from(Users user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().name(),
                user.getCreatedAt());
    }
}
