package com.akash.cst.user.exception;

/**
 * Thrown when someone signs up with an email that already exists.
 * GlobalExceptionHandler turns it into 409 Conflict.
 *
 * Why RuntimeException?
 *   - No need to write "throws" on every method.
 *   - @Transactional rolls back automatically on a RuntimeException.
 */
public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException(String email) {
        super("Email already registered: " + email);
    }
}
