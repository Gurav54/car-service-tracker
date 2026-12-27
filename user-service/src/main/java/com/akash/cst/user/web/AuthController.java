package com.akash.cst.user.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.akash.cst.user.dto.LoginRequest;
import com.akash.cst.user.dto.TokenResponse;
import com.akash.cst.user.service.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Login endpoint. Public: SecurityConfig has .requestMatchers("/api/auth/**").permitAll(),
 * because a user who is logging in has no token yet.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * POST /api/auth/login
     *
     * Flow:
     *   Step 1: @Valid checks the body (empty email/password -> 400)
     *   Step 2: AuthService checks the password and creates a token (wrong -> 401)
     *   Step 3: 200 OK + { accessToken, tokenType, expiresIn }
     *
     * 200 and not 201: login does not create a resource on the server. It only hands out a token.
     */
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
