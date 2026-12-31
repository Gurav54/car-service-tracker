package com.akash.cst.user.web;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.akash.cst.user.dto.SignupRequest;
import com.akash.cst.user.dto.UserResponse;
import com.akash.cst.user.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import java.util.UUID;

/**
 * HTTP layer only. No business logic here (thin controller).
 * The controller takes the request, calls the service, and returns the HTTP response.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * POST /api/users/signup
     *
     * Flow:
     *   Step 1: @Valid checks SignupRequest (bad input -> 400, our code is not called)
     *   Step 2: service creates the user (duplicate email -> 409)
     *   Step 3: return 201 Created + Location header + the new user
     *
     * Example response header: Location: http://localhost:8081/api/users/7fadf465-...
     */
    @PostMapping("/signup")
    public ResponseEntity<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
        // Step 2
        UserResponse created = userService.signup(request);

        // Step 3: build the address of the new user (GET /api/users/{id} comes later)
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/users/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity.created(location).body(created);   // 201 Created
    }
    
    /**
     * GET /api/users/me  -> the profile of the logged-in user.
     *
     * Needs a token. SecurityConfig already protects it (anyRequest().authenticated()),
     * so without a valid token Spring returns 401 before this method runs.
     *
     * [IMPORTANT] We take the user id from the TOKEN, never from the URL.
     *   If the URL had an id (/api/users/{id}), anyone could change it and read
     *   another person's profile. That bug is called IDOR.
     *
     * Flow:
     *   Step 1: Spring gives us the checked token as a Jwt object (@AuthenticationPrincipal)
     *   Step 2: read the user id from the "sub" claim (we put it there at login)
     *   Step 3: load the user and return 200 with the profile
     *
     * Example:
     *   Request:  GET /api/users/me   Authorization: Bearer eyJhbGciOiJSUzI1NiJ9...
     *   Response: 200 { "id": "7fadf465-...", "email": "akash@test.com", "fullName": "Akash", ... }
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        // Step 1 + 2: "sub" is a String in the token, so we turn it into a UUID.
        UUID userId = UUID.fromString(jwt.getSubject());

        // Step 3: the service finds the user (not found -> 404) and returns a safe DTO.
        UserResponse user = userService.getUserById(userId);
        return ResponseEntity.ok(user);
    }
}
