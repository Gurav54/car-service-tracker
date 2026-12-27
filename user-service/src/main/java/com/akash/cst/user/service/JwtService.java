package com.akash.cst.user.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.akash.cst.user.domain.Users;

import lombok.RequiredArgsConstructor;

/**
 * Creates (signs) access tokens. Used ONLY at login (Flow A).
 *
 * It uses the JwtEncoder bean from JwtConfig, which signs with the PRIVATE key (RS256).
 * Other services will only VERIFY these tokens with the public key; they can never create one.
 *
 * A token has 3 parts: header . payload . signature
 *   header    -> {"alg":"RS256"}
 *   payload   -> the claims we put below (who, roles, when it expires)
 *   signature -> the "stamp" made with the private key
 *
 * Example payload (paste a token at jwt.io to see it):
 *   {
 *     "iss":   "cst-user-service",
 *     "sub":   "7fadf465-1c2b-4d6e-9f00-123456789abc",   <- user id
 *     "email": "akash@test.com",
 *     "roles": ["USER"],
 *     "iat":   1767000000,                              <- issued at (seconds)
 *     "exp":   1767000900                               <- expires 15 min later
 *   }
 *
 * [IMPORTANT] Never put secrets (password, hash) in a token.
 *             The payload is only Base64, anyone can read it. The signature only stops CHANGES.
 */
@Service
@RequiredArgsConstructor
public class JwtService {

    // [IMPORTANT] Short life = small damage if a token is stolen (stateless tokens can't be cancelled).
    public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(15);

    private static final String ISSUER = "cst-user-service";

    private final JwtEncoder jwtEncoder;

    public String generateAccessToken(Users user) {
        // Step 1: one clock reading, so "issued at" and "expires at" match exactly.
        Instant now = Instant.now();

        // Step 2: build the claims (the payload).
        //   sub = user id (not email): the id never changes, an email can.
        //   roles is a list, so a user can have more than one role later.
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plus(ACCESS_TOKEN_TTL))
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("roles", List.of(user.getRole().name()))
                .build();

        // Step 3: sign with the private key (RS256) and return the token string "xxxxx.yyyyy.zzzzz".
        return jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }
}
