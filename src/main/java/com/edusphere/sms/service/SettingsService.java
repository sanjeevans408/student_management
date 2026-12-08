package com.edusphere.sms.service;

import com.edusphere.sms.model.GradingRule;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.SystemSetting;
import com.edusphere.sms.repository.SystemSettingRepository;
import com.edusphere.sms.service.exception.DemoRestrictionException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.List;

/**
 * Manages global grading scale, attendance threshold, and login security settings.
 */
public class SettingsService {

    private final SystemSettingRepository settingRepository;
    private final AuditLogService auditLogService;

    public SettingsService(SystemSettingRepository settingRepository, AuditLogService auditLogService) {
        this.settingRepository = settingRepository;
        this.auditLogService = auditLogService;
    }

    public SystemSetting getSettings() {
        return settingRepository.findDefaultConfig().orElseGet(this::buildFallbackSettings);
    }

    public SystemSetting updateSettings(SystemSetting updated) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        if (SessionManager.getInstance().isDemoSession()) {
            throw new DemoRestrictionException("Demo admin cannot alter global system settings.");
        }

        String instName = ValidationUtil.requireNonBlank(updated.getInstitutionName(), "Institution name");
        ValidationUtil.requireRange(updated.getAttendanceThresholdPercent(), 1.0, 100.0, "Attendance threshold");
        ValidationUtil.requireRange(updated.getMaxLoginAttempts(), 1, 20, "Max login attempts");

        if (updated.getGradingScale() == null || updated.getGradingScale().isEmpty()) {
            throw new ValidationException("At least one grading scale rule is required.");
        }
        for (GradingRule rule : updated.getGradingScale()) {
            ValidationUtil.requireNonBlank(rule.getGrade(), "Grade label");
            ValidationUtil.requireRange(rule.getMinPercentage(), 0.0, 100.0, "Min percentage");
            ValidationUtil.requireRange(rule.getMaxPercentage(), 0.0, 100.0, "Max percentage");
            if (rule.getMinPercentage() > rule.getMaxPercentage()) {
                throw new ValidationException("Min percentage cannot exceed max percentage for grade " + rule.getGrade());
            }
        }

        SystemSetting current = getSettings();
        if (current.getId() == null) {
            current.setId(new ObjectId());
        }
        current.setKey(SystemSettingRepository.DEFAULT_KEY);
        current.setInstitutionName(instName);
        current.setAttendanceThresholdPercent(updated.getAttendanceThresholdPercent());
        current.setMaxLoginAttempts(updated.getMaxLoginAttempts());
        current.setGradingScale(updated.getGradingScale());
        current.setUpdatedBy(SessionManager.getInstance().getCurrentUser().getUsername());
        current.setUpdatedAt(Instant.now());

        settingRepository.saveConfig(current);
        auditLogService.log("UPDATE_SETTINGS", "SETTINGS", current.getKey(),
                "Updated attendance threshold to " + current.getAttendanceThresholdPercent() + "%");
        return current;
    }

    private SystemSetting buildFallbackSettings() {
        SystemSetting setting = new SystemSetting();
        setting.setId(new ObjectId());
        setting.setKey(SystemSettingRepository.DEFAULT_KEY);
        setting.setInstitutionName("EduSphere Institute of Technology");
        setting.setAttendanceThresholdPercent(75.0);
        setting.setMaxLoginAttempts(5);
        setting.setGradingScale(List.of(
                new GradingRule("A+", 90.0, 100.0, 4.0),
                new GradingRule("A", 80.0, 89.99, 3.7),
                new GradingRule("B+", 70.0, 79.99, 3.3),
                new GradingRule("B", 60.0, 69.99, 3.0),
                new GradingRule("C", 50.0, 59.99, 2.0),
                new GradingRule("D", 40.0, 49.99, 1.0),
                new GradingRule("F", 0.0, 39.99, 0.0)
        ));
        return setting;
    }
}
