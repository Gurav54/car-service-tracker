package com.akash.cst.user.exception;

// RuntimeException: har method par "throws" likhne ki zarurat nahi,
// aur @Transactional runtime exception par apne aap rollback karta hai.
public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException(String email) {
        super("Email already registered: " + email);
    }
}
