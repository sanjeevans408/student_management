package com.edusphere.sms.service.exception;

/**
 * Base application exception for domain and business-rule errors.
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
