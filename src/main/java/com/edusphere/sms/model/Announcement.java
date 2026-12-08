package com.edusphere.sms.model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.time.Instant;

/**
 * Targeted announcement/notice document stored in the {@code announcements} collection.
 */
public class Announcement {

    @BsonId
    private ObjectId id;
    private String title;
    private String content;
    private String targetRole;
    private ObjectId targetClassId;
    private ObjectId targetDepartmentId;
    private ObjectId authorUserId;
    private String authorName;
    private String priority;
    private boolean pinned = false;
    private boolean demo = false;
    private Instant createdAt;
    private Instant expiresAt;

    public Announcement() {
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public void setTargetRole(String targetRole) {
        this.targetRole = targetRole;
    }

    public ObjectId getTargetClassId() {
        return targetClassId;
    }

    public void setTargetClassId(ObjectId targetClassId) {
        this.targetClassId = targetClassId;
    }

    public ObjectId getTargetDepartmentId() {
        return targetDepartmentId;
    }

    public void setTargetDepartmentId(ObjectId targetDepartmentId) {
        this.targetDepartmentId = targetDepartmentId;
    }

    public ObjectId getAuthorUserId() {
        return authorUserId;
    }

    public void setAuthorUserId(ObjectId authorUserId) {
        this.authorUserId = authorUserId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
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

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }
}
