package com.edusphere.sms.model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Global system configuration document stored in the {@code settings} collection.
 */
public class SystemSetting {

    @BsonId
    private ObjectId id;
    private String key;
    private String institutionName;
    private double attendanceThresholdPercent;
    private int maxLoginAttempts;
    private List<GradingRule> gradingScale = new ArrayList<>();
    private String updatedBy;
    private Instant updatedAt;

    public SystemSetting() {
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getInstitutionName() {
        return institutionName;
    }

    public void setInstitutionName(String institutionName) {
        this.institutionName = institutionName;
    }

    public double getAttendanceThresholdPercent() {
        return attendanceThresholdPercent;
    }

    public void setAttendanceThresholdPercent(double attendanceThresholdPercent) {
        this.attendanceThresholdPercent = attendanceThresholdPercent;
    }

    public int getMaxLoginAttempts() {
        return maxLoginAttempts;
    }

    public void setMaxLoginAttempts(int maxLoginAttempts) {
        this.maxLoginAttempts = maxLoginAttempts;
    }

    public List<GradingRule> getGradingScale() {
        return gradingScale;
    }

    public void setGradingScale(List<GradingRule> gradingScale) {
        this.gradingScale = gradingScale != null ? gradingScale : new ArrayList<>();
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
