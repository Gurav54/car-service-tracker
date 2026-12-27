package com.akash.cst.user.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

import com.akash.cst.user.domain.Users;
import com.akash.cst.user.dto.LoginRequest;
import com.akash.cst.user.dto.TokenResponse;
import com.akash.cst.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Login logic (Flow A). The PASSWORD is checked here, once. Tokens are not checked here.
 *
 * Login flow:
 *   AuthController -> AuthService.login()
 *     Step 1: AuthenticationManager checks email + password
 *               -> AppUserDetailsService loads the user card from DB
 *               -> BCrypt compares password with the hash
 *               -> account must not be disabled
 *     Step 2: load our Users entity (we need the id for the token)
 *     Step 3: JwtService signs a new 15-minute token
 *   Wrong email / wrong password / disabled -> AuthenticationException -> 401 (GlobalExceptionHandler)
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final JwtService jwtService;

    public TokenResponse login(LoginRequest request) {
        String email = request.email().trim();

        // Step 1: [IMPORTANT] the real check. If anything is wrong, this line throws an
        //         AuthenticationException and the code below never runs.
        //         UsernamePasswordAuthenticationToken here is just an "envelope" holding
        //         email + password for the manager. It is NOT our JWT.
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));

        // Step 2: password was correct, so the user exists. We load our entity to get the id.
        //         (The manager's user card only has email, hash, roles and status, no id.)
        //         orElseThrow is only a safety net, e.g. the user was deleted a millisecond ago.
        Users user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        // Step 3: create the token and send it back with its life in seconds (900).
        String token = jwtService.generateAccessToken(user);
        return TokenResponse.bearer(token, JwtService.ACCESS_TOKEN_TTL.toSeconds());
    }
}
