package com.edusphere.sms.service.exception;

/**
 * Thrown when authentication fails, an account is locked/inactive, or credentials are invalid.
 */
public class AuthenticationException extends AppException {

    public AuthenticationException(String message) {
        super(message);
    }
}
