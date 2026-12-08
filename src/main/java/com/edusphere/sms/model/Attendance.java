package com.edusphere.sms.model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Attendance document stored in the {@code attendance} collection.
 */
public class Attendance {

    @BsonId
    private ObjectId id;
    private ObjectId studentId;
    private ObjectId classId;
    private ObjectId subjectId;
    private LocalDate date;
    private AttendanceStatus status;
    private ObjectId markedByUserId;
    private String remarks;
    private boolean demo = false;
    private Instant createdAt;
    private Instant updatedAt;

    public Attendance() {
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public ObjectId getStudentId() {
        return studentId;
    }

    public void setStudentId(ObjectId studentId) {
        this.studentId = studentId;
    }

    public ObjectId getClassId() {
        return classId;
    }

    public void setClassId(ObjectId classId) {
        this.classId = classId;
    }

    public ObjectId getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(ObjectId subjectId) {
        this.subjectId = subjectId;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public void setStatus(AttendanceStatus status) {
        this.status = status;
    }

    public ObjectId getMarkedByUserId() {
        return markedByUserId;
    }

    public void setMarkedByUserId(ObjectId markedByUserId) {
        this.markedByUserId = markedByUserId;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public boolean isDemo() {
        return demo;
    }

    public void setDemo(boolean demo) {
        this.demo = demo;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
