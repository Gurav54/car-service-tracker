package com.akash.cst.user.exception;

/**
 * Thrown when we look for a user by id and it is not in the database.
 * GlobalExceptionHandler turns it into 404 Not Found.
 *
 * When can this happen with a valid token?
 *   Example: Akash logs in and gets a token. Then his account is deleted.
 *   His token is still valid for up to 15 minutes, but the user row is gone.
 *   So GET /api/users/me finds nothing -> 404.
 */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException() {
        super("User not found");
    }
}
