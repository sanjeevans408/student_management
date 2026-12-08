package com.edusphere.sms.service;

import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.DataSeeder;
import com.edusphere.sms.repository.UserRepository;
import com.edusphere.sms.service.exception.DemoRestrictionException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.PasswordUtil;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.List;

/**
 * Admin user management service with RBAC and demo-mode safeguards.
 */
public class UserService {

    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final DataSeeder dataSeeder;

    public UserService(UserRepository userRepository, AuditLogService auditLogService, DataSeeder dataSeeder) {
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.dataSeeder = dataSeeder;
    }

    public List<User> searchUsers(String query, Role roleFilter) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        return userRepository.search(query, roleFilter);
    }

    public User createUser(String username, String password, String email, String fullName, Role role, boolean mustChangePassword) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String cleanUser = ValidationUtil.requireValidUsername(username);
        String cleanEmail = ValidationUtil.requireValidEmail(email, "Email");
        String cleanName = ValidationUtil.requireNonBlank(fullName, "Full name");
        ValidationUtil.requireStrongPassword(password);
        if (role == null) {
            throw new ValidationException("Role is required.");
        }
        if (userRepository.findByUsername(cleanUser).isPresent()) {
            throw new ValidationException("Username '" + cleanUser + "' already exists.");
        }

        Instant now = Instant.now();
        User user = new User();
        user.setId(new ObjectId());
        user.setUsername(cleanUser);
        user.setPasswordHash(PasswordUtil.hash(password));
        user.setEmail(cleanEmail);
        user.setFullName(cleanName);
        user.setRole(role);
        user.setActive(true);
        user.setLocked(false);
        user.setFailedLoginAttempts(0);
        user.setMustChangePassword(mustChangePassword);
        user.setDemo(SessionManager.getInstance().isDemoSession());
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        userRepository.insert(user);
        auditLogService.log("CREATE_USER", "USERS", user.getUsername(), "Created user with role " + role);
        return user;
    }

    public void setAccountActive(ObjectId userId, boolean active) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        User target = requireTargetUser(userId);
        if (target.isDemo() && !active) {
            throw new DemoRestrictionException("Demo accounts cannot be deactivated.");
        }
        if (SessionManager.getInstance().isDemoSession() && !target.isDemo()) {
            throw new DemoRestrictionException("Demo admin cannot modify real user accounts.");
        }
        if (SessionManager.getInstance().getCurrentUser().getId().equals(userId) && !active) {
            throw new ValidationException("You cannot deactivate your own account.");
        }
        userRepository.setActiveState(userId, active);
        auditLogService.log(active ? "ACTIVATE_USER" : "DEACTIVATE_USER", "USERS", target.getUsername(),
                "Set active=" + active);
    }

    public void unlockAccount(ObjectId userId) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        User target = requireTargetUser(userId);
        if (SessionManager.getInstance().isDemoSession() && !target.isDemo()) {
            throw new DemoRestrictionException("Demo admin cannot unlock real user accounts.");
        }
        userRepository.setLockState(userId, false);
        auditLogService.log("UNLOCK_USER", "USERS", target.getUsername(), "Account unlocked by admin");
    }

    public void resetUserPassword(ObjectId userId, String newPassword, boolean forceChangeOnLogin) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        User target = requireTargetUser(userId);
        if (target.isDemo()) {
            throw new DemoRestrictionException("Demo account passwords cannot be changed.");
        }
        if (SessionManager.getInstance().isDemoSession() && !target.isDemo()) {
            throw new DemoRestrictionException("Demo admin cannot reset passwords for real users.");
        }
        ValidationUtil.requireStrongPassword(newPassword);
        userRepository.updatePassword(userId, PasswordUtil.hash(newPassword), forceChangeOnLogin);
        auditLogService.log("ADMIN_RESET_PASSWORD", "USERS", target.getUsername(),
                "Password reset by administrator");
    }

    public void deleteUser(ObjectId userId) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        User target = requireTargetUser(userId);
        if (target.isDemo()) {
            throw new DemoRestrictionException("Demo accounts cannot be deleted.");
        }
        if (SessionManager.getInstance().isDemoSession()) {
            throw new DemoRestrictionException("Demo admin cannot delete real users.");
        }
        if (SessionManager.getInstance().getCurrentUser().getId().equals(userId)) {
            throw new ValidationException("You cannot delete your own account.");
        }
        userRepository.deleteById(userId);
        auditLogService.log("DELETE_USER", "USERS", target.getUsername(), "Deleted user account");
    }

    /**
     * Restores all demo records to their seeded initial state. Real Admin only.
     */
    public void resetDemoData() {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        if (!SessionManager.getInstance().isRealAdmin()) {
            throw new DemoRestrictionException("Only a real administrator can reset demo data.");
        }
        dataSeeder.resetDemoData();
        auditLogService.log("RESET_DEMO_DATA", "SYSTEM", "DEMO", "Restored demo dataset to original state");
    }

    private User requireTargetUser(ObjectId userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ValidationException("User account not found."));
    }
}
