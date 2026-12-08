package com.edusphere.sms.service;

import com.edusphere.sms.config.AppConfig;
import com.edusphere.sms.model.DemoSession;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.DemoSessionRepository;
import com.edusphere.sms.repository.UserRepository;
import com.edusphere.sms.service.exception.AuthenticationException;
import com.edusphere.sms.service.exception.DemoRestrictionException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.PasswordUtil;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Handles standard credential login, 5-attempt lockout, password changes/resets,
 * logout, and one-click Demo Mode login with 30-minute TTL sessions.
 */
public class AuthService {

    private static final int DEFAULT_MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final DemoSessionRepository demoSessionRepository;
    private final SettingsService settingsService;
    private final AuditLogService auditLogService;
    private final AppConfig appConfig;

    public AuthService(UserRepository userRepository,
                       DemoSessionRepository demoSessionRepository,
                       SettingsService settingsService,
                       AuditLogService auditLogService) {
        this(userRepository, demoSessionRepository, settingsService, auditLogService, AppConfig.getInstance());
    }

    public AuthService(UserRepository userRepository,
                       DemoSessionRepository demoSessionRepository,
                       SettingsService settingsService,
                       AuditLogService auditLogService,
                       AppConfig appConfig) {
        this.userRepository = userRepository;
        this.demoSessionRepository = demoSessionRepository;
        this.settingsService = settingsService;
        this.auditLogService = auditLogService;
        this.appConfig = appConfig;
    }

    public User login(String username, String password) {
        String cleanUser = ValidationUtil.requireNonBlank(username, "Username");
        String cleanPass = ValidationUtil.requireNonBlank(password, "Password");

        User user = userRepository.findByUsername(cleanUser)
                .orElseThrow(() -> {
                    auditLogService.logForUser(null, false, "LOGIN_FAILED", "AUTH", cleanUser,
                            "Unknown username attempt: " + cleanUser);
                    return new AuthenticationException("Invalid username or password.");
                });

        if (user.isDemo() && !appConfig.isDemoEnabled()) {
            throw new AuthenticationException("Demo mode is disabled in configuration.");
        }
        if (!user.isActive()) {
            throw new AuthenticationException("Account is deactivated. Contact an administrator.");
        }
        if (user.isLocked()) {
            throw new AuthenticationException("Account is locked due to multiple failed attempts. Contact an administrator.");
        }

        if (!PasswordUtil.verify(cleanPass, user.getPasswordHash())) {
            if (!user.isDemo()) {
                int maxAttempts = Math.max(1, settingsService.getSettings().getMaxLoginAttempts());
                int attempts = user.getFailedLoginAttempts() + 1;
                boolean lockNow = attempts >= maxAttempts;
                userRepository.recordFailedAttempt(user.getId(), attempts, lockNow);
                auditLogService.logForUser(user, false, "LOGIN_FAILED", "AUTH", user.getUsername(),
                        lockNow ? "Account locked after " + attempts + " failed attempts"
                                : "Failed login attempt " + attempts + "/" + maxAttempts);
                if (lockNow) {
                    throw new AuthenticationException("Account locked after " + maxAttempts + " failed login attempts.");
                }
                throw new AuthenticationException("Invalid username or password. Remaining attempts: " + (maxAttempts - attempts));
            }
            throw new AuthenticationException("Invalid demo credentials.");
        }

        userRepository.recordSuccessfulLogin(user.getId());
        user.setFailedLoginAttempts(0);
        user.setLastLoginAt(Instant.now());

        if (user.isDemo()) {
            return startDemoSession(user);
        }

        SessionManager.getInstance().startSession(user, false, null, null);
        auditLogService.logForUser(user, false, "LOGIN", "AUTH", user.getUsername(), "User signed in");
        return user;
    }

    /**
     * One-click demo login for Admin, Teacher, or Student.
     */
    public User loginDemoRole(Role role) {
        if (!appConfig.isDemoEnabled()) {
            throw new DemoRestrictionException("Demo mode is currently disabled (demo.enabled=false).");
        }
        String username = switch (role) {
            case ADMIN -> "demo.admin";
            case TEACHER -> "demo.teacher";
            case STUDENT -> "demo.student";
        };
        User demoUser = userRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationException("Demo account '" + username + "' is not seeded."));
        if (!demoUser.isActive()) {
            throw new AuthenticationException("Demo account is inactive.");
        }
        userRepository.recordSuccessfulLogin(demoUser.getId());
        return startDemoSession(demoUser);
    }

    private User startDemoSession(User demoUser) {
        int ttlMinutes = Math.max(1, appConfig.getDemoSessionTtlMinutes());
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttlMinutes, ChronoUnit.MINUTES);
        String token = UUID.randomUUID().toString();

        DemoSession session = new DemoSession();
        session.setId(new ObjectId());
        session.setSessionToken(token);
        session.setUserId(demoUser.getId());
        session.setUsername(demoUser.getUsername());
        session.setRole(demoUser.getRole());
        session.setCreatedAt(now);
        session.setExpiresAt(expiresAt);
        demoSessionRepository.insert(session);

        SessionManager.getInstance().startSession(demoUser, true, token, expiresAt);
        auditLogService.logForUser(demoUser, true, "DEMO_LOGIN", "AUTH", demoUser.getUsername(),
                "DEMO session started (expires in " + ttlMinutes + "m)");
        return demoUser;
    }

    public void logout() {
        User current = SessionManager.getInstance().getCurrentUser();
        boolean wasDemo = SessionManager.getInstance().isDemoSession();
        String token = SessionManager.getInstance().getDemoSessionToken();
        if (current != null) {
            auditLogService.logForUser(current, wasDemo, "LOGOUT", "AUTH", current.getUsername(), "User signed out");
        }
        if (token != null) {
            demoSessionRepository.deleteByToken(token);
        }
        SessionManager.getInstance().clear();
    }

    public void changeOwnPassword(String currentPassword, String newPassword) {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.isDemo() || SessionManager.getInstance().isDemoSession()) {
            throw new DemoRestrictionException("Demo account passwords cannot be changed.");
        }
        if (!PasswordUtil.verify(currentPassword, current.getPasswordHash())) {
            throw new AuthenticationException("Current password is incorrect.");
        }
        ValidationUtil.requireStrongPassword(newPassword);
        if (currentPassword.equals(newPassword)) {
            throw new ValidationException("New password must differ from current password.");
        }
        String newHash = PasswordUtil.hash(newPassword);
        userRepository.updatePassword(current.getId(), newHash, false);
        current.setPasswordHash(newHash);
        current.setMustChangePassword(false);
        auditLogService.log("CHANGE_PASSWORD", "AUTH", current.getUsername(), "User updated own password");
    }

    /**
     * Self-service forgot-password verification by username + registered email, issuing a temporary password
     * and forcing a password change on next login (disabled for demo accounts).
     */
    public String requestPasswordReset(String username, String email) {
        String cleanUser = ValidationUtil.requireNonBlank(username, "Username");
        String cleanEmail = ValidationUtil.requireValidEmail(email, "Email");

        User user = userRepository.findByUsername(cleanUser)
                .orElseThrow(() -> new AuthenticationException("No matching account found for the supplied username and email."));
        if (user.isDemo()) {
            throw new DemoRestrictionException("Demo account passwords cannot be reset.");
        }
        if (user.getEmail() == null || !user.getEmail().equalsIgnoreCase(cleanEmail)) {
            throw new AuthenticationException("No matching account found for the supplied username and email.");
        }

        String tempPassword = "Temp@" + UUID.randomUUID().toString().substring(0, 8);
        userRepository.updatePassword(user.getId(), PasswordUtil.hash(tempPassword), true);
        userRepository.setLockState(user.getId(), false);
        auditLogService.logForUser(user, false, "FORGOT_PASSWORD_RESET", "AUTH", user.getUsername(),
                "Temporary password issued via self-service reset");
        return tempPassword;
    }

    public int getDefaultMaxAttempts() {
        return DEFAULT_MAX_ATTEMPTS;
    }
}
