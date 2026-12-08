package com.edusphere.sms.service;

import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.service.exception.AuthorizationException;

import java.time.Duration;
import java.time.Instant;

/**
 * Thread-safe holder for the active desktop user session, RBAC checks, and 30-minute demo session expiry.
 */
public final class SessionManager {

    private static final SessionManager INSTANCE = new SessionManager();

    private User currentUser;
    private boolean demoSession;
    private String demoSessionToken;
    private Instant demoExpiresAt;

    private SessionManager() {
    }

    public static SessionManager getInstance() {
        return INSTANCE;
    }

    public synchronized void startSession(User user, boolean demoSession, String demoSessionToken, Instant demoExpiresAt) {
        this.currentUser = user;
        this.demoSession = demoSession;
        this.demoSessionToken = demoSessionToken;
        this.demoExpiresAt = demoExpiresAt;
    }

    public synchronized void clear() {
        this.currentUser = null;
        this.demoSession = false;
        this.demoSessionToken = null;
        this.demoExpiresAt = null;
    }

    public synchronized User getCurrentUser() {
        return currentUser;
    }

    public synchronized boolean isAuthenticated() {
        return currentUser != null && !isDemoSessionExpired();
    }

    public synchronized boolean isDemoSession() {
        return currentUser != null && (demoSession || currentUser.isDemo());
    }

    public synchronized boolean isDemoSessionExpired() {
        if (!isDemoSession() || demoExpiresAt == null) {
            return false;
        }
        return Instant.now().isAfter(demoExpiresAt);
    }

    public synchronized long getRemainingDemoMinutes() {
        if (!isDemoSession() || demoExpiresAt == null) {
            return 0;
        }
        long mins = Duration.between(Instant.now(), demoExpiresAt).toMinutes();
        return Math.max(0, mins);
    }

    public synchronized String getDemoSessionToken() {
        return demoSessionToken;
    }

    public synchronized Instant getDemoExpiresAt() {
        return demoExpiresAt;
    }

    public synchronized boolean hasRole(Role role) {
        return currentUser != null && currentUser.getRole() == role;
    }

    public synchronized boolean isRealAdmin() {
        return currentUser != null
                && currentUser.getRole() == Role.ADMIN
                && !isDemoSession();
    }

    public synchronized void requireAuthenticated() {
        if (currentUser == null) {
            throw new AuthorizationException("You must be signed in to perform this action.");
        }
        if (isDemoSessionExpired()) {
            throw new AuthorizationException("Your 30-minute demo session has expired. Please sign in again.");
        }
    }

    public synchronized void requireRole(Role... allowedRoles) {
        requireAuthenticated();
        for (Role role : allowedRoles) {
            if (currentUser.getRole() == role) {
                return;
            }
        }
        throw new AuthorizationException("Access denied: insufficient permissions for this action.");
    }
}
