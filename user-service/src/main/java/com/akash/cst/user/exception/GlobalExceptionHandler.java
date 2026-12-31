package com.akash.cst.user.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Catches errors from all controllers in one place and turns them into clean JSON.
 *
 * ProblemDetail is the standard error format (RFC 9457), built into Spring Boot.
 * Example:
 *   { "status": 409, "title": "Email already exists", "detail": "Email already registered: akash@test.com" }
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 409: the email is already registered (our own check in UserService found it).
    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ProblemDetail handleEmailExists(EmailAlreadyExistsException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Email already exists");
        return pd;
    }

    // 404: the user id from the token is not in the database (e.g. account deleted after login).
    @ExceptionHandler(UserNotFoundException.class)
    public ProblemDetail handleUserNotFound(UserNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("User not found");
        return pd;
    }

    // 409: race condition.
    // Example: two sign-ups with the same email arrive at the same moment.
    //   Both run existsByEmail() -> both get false -> both try to save.
    //   The DB UNIQUE rule (uk_users_email) stops the second one, and we return 409 here.
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Email already registered");
        pd.setTitle("Duplicate data");
        return pd;
    }

    // 401: login failed (wrong email, wrong password, or disabled account).
    // [IMPORTANT] Same message for all cases on purpose.
    //   If we said "email not found" vs "wrong password", an attacker could find out
    //   which emails are registered in our app (user enumeration).
    // AuthenticationException is the parent of BadCredentialsException, DisabledException, etc.
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        pd.setTitle("Login failed");
        return pd;
    }

    // 400: @Valid failed. We send the message for each wrong field.
    // Example: { "status": 400, "errors": { "password": "Password must be between 8 and 72 characters" } }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        // Step 1: collect "field -> message" for every failed rule (first message per field)
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(err -> errors.putIfAbsent(err.getField(), err.getDefaultMessage()));

        // Step 2: build the 400 response and attach the field errors
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        pd.setTitle("Invalid request");
        pd.setProperty("errors", errors);
        return pd;
    }
}
