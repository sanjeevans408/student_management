package com.edusphere.sms.service.exception;

/**
 * Thrown when the current user lacks permission for an action.
 */
public class AuthorizationException extends AppException {

    public AuthorizationException(String message) {
        super(message);
    }
}
