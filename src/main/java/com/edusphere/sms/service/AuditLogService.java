package com.edusphere.sms.service;

import com.edusphere.sms.model.AuditLog;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.AuditLogRepository;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;

/**
 * Records and queries security/business audit trail events.
 */
public class AuditLogService {

    private static final Logger LOG = LoggerFactory.getLogger(AuditLogService.class);
    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void log(String action, String module, String targetId, String details) {
        User user = SessionManager.getInstance().getCurrentUser();
        boolean isDemo = SessionManager.getInstance().isDemoSession();
        logForUser(user, isDemo, action, module, targetId, details);
    }

    public void logForUser(User user, boolean isDemo, String action, String module, String targetId, String details) {
        try {
            AuditLog entry = new AuditLog();
            entry.setId(new ObjectId());
            if (user != null) {
                entry.setUserId(user.getId());
                entry.setUsername(user.getUsername());
                entry.setRole(user.getRole() != null ? user.getRole().name() : "UNKNOWN");
            } else {
                entry.setUsername("ANONYMOUS");
                entry.setRole("NONE");
            }
            entry.setAction(isDemo ? "[DEMO] " + action : action);
            entry.setModule(module);
            entry.setTargetId(targetId);
            entry.setDetails(details);
            entry.setDemo(isDemo);
            entry.setTimestamp(Instant.now());
            auditLogRepository.insert(entry);
        } catch (Exception e) {
            LOG.warn("Unable to persist audit log ({}/{}): {}", module, action, e.getMessage());
        }
    }

    public List<AuditLog> searchLogs(String query, String module, Boolean demoOnly, int limit) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        return auditLogRepository.search(query, module, demoOnly, limit);
    }
}
