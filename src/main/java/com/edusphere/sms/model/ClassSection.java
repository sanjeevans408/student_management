package com.edusphere.sms.model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.time.Instant;

/**
 * Class/section cohort document stored in the {@code classes} collection.
 */
public class ClassSection {

    @BsonId
    private ObjectId id;
    private String name;
    private ObjectId courseId;
    private ObjectId departmentId;
    private ObjectId academicYearId;
    private int semester;
    private String section;
    private ObjectId classTeacherId;
    private int capacity;
    private boolean demo = false;
    private boolean active = true;
    private Instant createdAt;

    public ClassSection() {
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ObjectId getCourseId() {
        return courseId;
    }

    public void setCourseId(ObjectId courseId) {
        this.courseId = courseId;
    }

    public ObjectId getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(ObjectId departmentId) {
        this.departmentId = departmentId;
    }

    public ObjectId getAcademicYearId() {
        return academicYearId;
    }

    public void setAcademicYearId(ObjectId academicYearId) {
        this.academicYearId = academicYearId;
    }

    public int getSemester() {
        return semester;
    }

    public void setSemester(int semester) {
        this.semester = semester;
    }

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    public ObjectId getClassTeacherId() {
        return classTeacherId;
    }

    public void setClassTeacherId(ObjectId classTeacherId) {
        this.classTeacherId = classTeacherId;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public boolean isDemo() {
        return demo;
    }

    public void setDemo(boolean demo) {
        this.demo = demo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
