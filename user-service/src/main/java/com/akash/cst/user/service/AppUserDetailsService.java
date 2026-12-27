package com.akash.cst.user.service;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.akash.cst.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Loads a user from our database for Spring Security.
 *
 * Login flow:
 *   AuthenticationManager -> loadUserByUsername(email) -> users table
 *   -> returns the user's "card" (email, password hash, role, active)
 *   -> AuthenticationManager checks the password with BCrypt
 *
 * This class only FINDS the user. It never checks the password.
 * (Separation of concerns: "where users live" vs "how passwords are checked")
 *
 * Note: "User" below is Spring's class, not our Users entity.
 * We do not make Users implement UserDetails, so the entity stays free of security code.
 */
@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // Step 1: find the user by email. In our app the "username" is the email.
        //         Case does not matter (citext column + stringtype=unspecified).
        return userRepository.findByEmail(username.trim())

                // Step 2: convert our entity into Spring's UserDetails (no cast, we build a new object).
                //         Example: role USER -> authority "ROLE_USER"
                //                  is_active = false -> account disabled -> login refused
                .map(user -> User.withUsername(user.getEmail())
                        .password(user.getPasswordHash())
                        .roles(user.getRole().name())
                        .disabled(!user.isActive())
                        .build())

                // Step 3: no user -> exception. Keep the message generic (no email in logs).
                //         Spring turns this into BadCredentialsException, so the client
                //         gets the same error for a wrong email and a wrong password.
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}
