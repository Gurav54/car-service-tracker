package com.akash.cst.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Data that comes IN with POST /api/auth/login.
 *
 * Example request body:
 *   { "email": "akash@test.com", "password": "secret123" }
 *
 * No @Size rules here on purpose: at login we only check "is it filled in?".
 * Password rules (8-72 chars) belong to signup. A wrong password is simply a wrong password.
 */
public record LoginRequest(
        @NotBlank(message = "Email cannot be blank")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Password cannot be blank")
        String password
) {
}
