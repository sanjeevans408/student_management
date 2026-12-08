package com.edusphere.sms.model;

/**
 * Embedded grading scale rule stored inside {@link SystemSetting}.
 */
public class GradingRule {

    private String grade;
    private double minPercentage;
    private double maxPercentage;
    private double gradePoint;

    public GradingRule() {
    }

    public GradingRule(String grade, double minPercentage, double maxPercentage, double gradePoint) {
        this.grade = grade;
        this.minPercentage = minPercentage;
        this.maxPercentage = maxPercentage;
        this.gradePoint = gradePoint;
    }

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
    }

    public double getMinPercentage() {
        return minPercentage;
    }

    public void setMinPercentage(double minPercentage) {
        this.minPercentage = minPercentage;
    }

    public double getMaxPercentage() {
        return maxPercentage;
    }

    public void setMaxPercentage(double maxPercentage) {
        this.maxPercentage = maxPercentage;
    }

    public double getGradePoint() {
        return gradePoint;
    }

    public void setGradePoint(double gradePoint) {
        this.gradePoint = gradePoint;
    }
}
