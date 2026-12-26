package com.akash.cst.user.dto;

import java.time.Instant;
import java.util.UUID;

import com.akash.cst.user.domain.Users;

/**
 * Data that goes OUT to the client.
 *
 * passwordHash and active are left out on purpose, so they never leak in a response.
 *
 * Example response:
 *   { "id": "7fadf465-...", "email": "akash@test.com", "fullName": "Akash",
 *     "role": "USER", "createdAt": "2026-12-26T08:52:08Z" }
 */
public record UserResponse(UUID id, String email, String fullName, String role, Instant createdAt) {

    /** Converts an entity into this DTO. Kept here so the entity does not depend on DTOs. */
    public static UserResponse from(Users user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().name(),   // enum -> "USER"
                user.getCreatedAt());
    }
}
