package com.edusphere.sms.service.exception;

/**
 * Thrown when user input fails validation rules.
 */
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }
}
