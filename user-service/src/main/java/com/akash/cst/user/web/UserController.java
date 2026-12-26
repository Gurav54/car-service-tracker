package com.akash.cst.user.web;

import java.net.URI;

import org.springframework.http.ResponseEntity;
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
}
