package com.edusphere.sms.model;

import java.time.LocalDate;

/**
 * Embedded enrollment summary item stored inside {@link Student#getEnrollmentHistory()}.
 */
public class EnrollmentRecord {

    private String academicYear;
    private String courseName;
    private String className;
    private int semester;
    private String status;
    private LocalDate enrolledDate;

    public EnrollmentRecord() {
    }

    public EnrollmentRecord(String academicYear, String courseName, String className,
                            int semester, String status, LocalDate enrolledDate) {
        this.academicYear = academicYear;
        this.courseName = courseName;
        this.className = className;
        this.semester = semester;
        this.status = status;
        this.enrolledDate = enrolledDate;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public void setAcademicYear(String academicYear) {
        this.academicYear = academicYear;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public int getSemester() {
        return semester;
    }

    public void setSemester(int semester) {
        this.semester = semester;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getEnrolledDate() {
        return enrolledDate;
    }

    public void setEnrolledDate(LocalDate enrolledDate) {
        this.enrolledDate = enrolledDate;
    }
}
