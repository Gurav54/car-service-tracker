package com.akash.cst.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Data that comes IN with POST /api/users/signup.
 *
 * @Valid in the controller checks these rules before our code runs.
 * If a rule fails, GlobalExceptionHandler returns 400 with the field messages.
 *
 * Example request body:
 *   { "email": "akash@test.com", "password": "secret123", "fullName": "Akash" }
 *
 * Password max is 72 because BCrypt reads only the first 72 bytes.
 */
public record SignupRequest(
        @NotBlank(message = "Email cannot be blank")
        @Email(message = "Invalid email format")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,

        @NotBlank(message = "Password cannot be blank")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        @NotBlank(message = "Full name cannot be blank")
        @Size(max = 150, message = "Full name must not exceed 150 characters")
        String fullName
) {
}
