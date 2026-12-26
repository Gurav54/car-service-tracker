package com.akash.cst.user.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.akash.cst.user.domain.Users;
import com.akash.cst.user.dto.SignupRequest;
import com.akash.cst.user.dto.UserResponse;
import com.akash.cst.user.exception.EmailAlreadyExistsException;
import com.akash.cst.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Business logic for users.
 *
 * @RequiredArgsConstructor (Lombok) creates a constructor for the final fields.
 * This is constructor injection: easy to test with plain "new UserService(repo, encoder)".
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Sign-up flow:
     *   Step 1: clean the email (trim spaces)
     *   Step 2: stop if the email already exists -> 409
     *   Step 3: hash the password with BCrypt
     *   Step 4: save the new user
     *   Step 5: return a safe DTO (no password hash)
     *
     * @Transactional: all steps run as one unit. If something fails, nothing half-saved stays in the DB.
     */
    @Transactional
    public UserResponse signup(SignupRequest request) {
        // Step 1: remove extra spaces. Upper/lower case does not matter because the column is citext.
        String email = request.email().trim();

        // Step 2: friendly duplicate check (the DB UNIQUE rule is the real guarantee)
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        // Step 3: never store the real password, only its hash
        //         Example: "secret123" -> "$2a$10$..."
        String hash = passwordEncoder.encode(request.password());

        // Step 4: save
        Users saved = userRepository.save(new Users(email, hash, request.fullName().trim()));

        // Step 5: entity -> DTO
        return UserResponse.from(saved);
    }
}
