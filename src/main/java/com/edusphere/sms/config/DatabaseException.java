package com.edusphere.sms.config;

/**
 * Unchecked exception thrown when MongoDB Atlas is unreachable or a database operation fails.
 */
public class DatabaseException extends RuntimeException {

    public DatabaseException(String message) {
        super(message);
    }

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }
}
