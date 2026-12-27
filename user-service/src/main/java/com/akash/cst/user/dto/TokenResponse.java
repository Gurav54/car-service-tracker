package com.akash.cst.user.dto;

/**
 * Data that goes OUT after a successful login.
 *
 * Example response:
 *   { "accessToken": "eyJhbGciOiJSUzI1NiJ9...", "tokenType": "Bearer", "expiresIn": 900 }
 *
 * tokenType = "Bearer" tells the client how to send it back:
 *   Authorization: Bearer eyJhbGciOiJSUzI1NiJ9...
 * expiresIn = seconds until the token stops working (900 = 15 minutes),
 *   so the client knows when it needs a new one.
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    public static TokenResponse bearer(String accessToken, long expiresInSeconds) {
        return new TokenResponse(accessToken, "Bearer", expiresInSeconds);
    }
}
