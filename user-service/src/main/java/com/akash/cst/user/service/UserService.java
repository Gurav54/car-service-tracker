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

@Service
@RequiredArgsConstructor   // final fields ka constructor Lombok banata hai = constructor injection
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponse signup(SignupRequest request) {
        // Case ki chinta nahi, CITEXT column khud case-insensitive hai
        String email = request.email().trim();

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        // Plain password kabhi DB mein nahi jaata, sirf BCrypt hash
        String hash = passwordEncoder.encode(request.password());

        Users saved = userRepository.save(new Users(email, hash, request.fullName().trim()));
        return UserResponse.from(saved);
    }
}
