package com.edusphere.sms.service;

import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.AttendanceStatus;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.AttendanceRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.service.exception.AuthorizationException;
import com.edusphere.sms.service.exception.ValidationException;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Handles daily and subject-wise attendance marking, percentage calculation,
 * and low-attendance alert detection.
 */
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final TeacherRepository teacherRepository;
    private final SettingsService settingsService;
    private final AuditLogService auditLogService;

    public AttendanceService(AttendanceRepository attendanceRepository,
                             StudentRepository studentRepository,
                             ClassSectionRepository classSectionRepository,
                             TeacherRepository teacherRepository,
                             SettingsService settingsService,
                             AuditLogService auditLogService) {
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.classSectionRepository = classSectionRepository;
        this.teacherRepository = teacherRepository;
        this.settingsService = settingsService;
        this.auditLogService = auditLogService;
    }

    public List<Attendance> getClassAttendanceForDate(ObjectId classId, LocalDate date, ObjectId subjectId) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        verifyTeacherOwnsClass(classId);
        return attendanceRepository.findByClassAndDate(classId, date, subjectId);
    }

    public List<Attendance> getStudentAttendance(ObjectId studentId) {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.STUDENT) {
            Student self = studentRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Student profile not found."));
            if (!self.getId().equals(studentId)) {
                throw new AuthorizationException("Students can only view their own attendance.");
            }
        }
        return attendanceRepository.findByStudent(studentId);
    }

    public void markBulkAttendance(ObjectId classId, ObjectId subjectId, LocalDate date, List<Attendance> entries) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        if (classId == null || date == null) {
            throw new ValidationException("Class and date are required.");
        }
        verifyTeacherOwnsClass(classId);

        User marker = SessionManager.getInstance().getCurrentUser();
        boolean isDemo = SessionManager.getInstance().isDemoSession();
        Instant now = Instant.now();

        for (Attendance entry : entries) {
            if (entry.getStudentId() == null || entry.getStatus() == null) {
                throw new ValidationException("Each attendance entry must specify student and status.");
            }
            entry.setClassId(classId);
            entry.setSubjectId(subjectId);
            entry.setDate(date);
            entry.setMarkedByUserId(marker.getId());
            entry.setDemo(isDemo);
            if (entry.getCreatedAt() == null) {
                entry.setCreatedAt(now);
            }
            entry.setUpdatedAt(now);
            attendanceRepository.upsertAttendance(entry);
        }

        auditLogService.log("MARK_ATTENDANCE", "ATTENDANCE", classId.toHexString(),
                "Marked " + entries.size() + " attendance records for " + date);
    }

    /**
     * Computes attendance percentage treating PRESENT, LATE, and EXCUSED as attended.
     */
    public double calculateAttendancePercentage(List<Attendance> records) {
        if (records == null || records.isEmpty()) {
            return 100.0;
        }
        long attended = records.stream()
                .filter(a -> a.getStatus() == AttendanceStatus.PRESENT
                        || a.getStatus() == AttendanceStatus.LATE
                        || a.getStatus() == AttendanceStatus.EXCUSED)
                .count();
        return Math.round(((double) attended / records.size()) * 10000.0) / 100.0;
    }

    public List<LowAttendanceAlert> getLowAttendanceAlerts(ObjectId classId) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        double threshold = settingsService.getSettings().getAttendanceThresholdPercent();
        List<Student> students = classId != null
                ? studentRepository.findByClassId(classId)
                : studentRepository.findAll();

        List<Attendance> allRecords = classId != null
                ? attendanceRepository.findByClass(classId)
                : attendanceRepository.findAll();

        Map<ObjectId, List<Attendance>> byStudent = allRecords.stream()
                .collect(Collectors.groupingBy(Attendance::getStudentId));

        List<LowAttendanceAlert> alerts = new ArrayList<>();
        for (Student st : students) {
            List<Attendance> stuRecords = byStudent.getOrDefault(st.getId(), List.of());
            if (stuRecords.isEmpty()) {
                continue;
            }
            double pct = calculateAttendancePercentage(stuRecords);
            if (pct < threshold) {
                long absentCount = stuRecords.stream().filter(a -> a.getStatus() == AttendanceStatus.ABSENT).count();
                alerts.add(new LowAttendanceAlert(st.getRollNumber(), st.getFullName(), pct, absentCount, stuRecords.size()));
            }
        }
        return alerts;
    }

    private void verifyTeacherOwnsClass(ObjectId classId) {
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() != Role.TEACHER) {
            return;
        }
        Teacher teacher = teacherRepository.findByUserId(current.getId())
                .orElseThrow(() -> new AuthorizationException("Teacher profile not found."));
        ClassSection cs = classSectionRepository.findById(classId)
                .orElseThrow(() -> new ValidationException("Class not found."));
        if (cs.getClassTeacherId() != null && !cs.getClassTeacherId().equals(teacher.getId())) {
            throw new AuthorizationException("You are not assigned to class " + cs.getName());
        }
    }

    public record LowAttendanceAlert(String rollNumber, String studentName, double percentage,
                                     long absentSessions, int totalSessions) {
    }
}
