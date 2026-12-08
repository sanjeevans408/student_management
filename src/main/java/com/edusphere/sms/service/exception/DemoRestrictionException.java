package com.edusphere.sms.service.exception;

/**
 * Thrown when an operation violates demo-mode safeguards.
 */
public class DemoRestrictionException extends AuthorizationException {

    public DemoRestrictionException(String message) {
        super(message);
    }
}
