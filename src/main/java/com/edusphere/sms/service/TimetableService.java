package com.edusphere.sms.service;

import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.TimetableEntry;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.repository.TimetableRepository;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Manages weekly class schedules and prevents class, teacher, and room time conflicts.
 */
public class TimetableService {

    private final TimetableRepository timetableRepository;
    private final ClassSectionRepository classSectionRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final AuditLogService auditLogService;

    public TimetableService(TimetableRepository timetableRepository,
                            ClassSectionRepository classSectionRepository,
                            TeacherRepository teacherRepository,
                            StudentRepository studentRepository,
                            AuditLogService auditLogService) {
        this.timetableRepository = timetableRepository;
        this.classSectionRepository = classSectionRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.auditLogService = auditLogService;
    }

    public List<TimetableEntry> listForCurrentUser(ObjectId classFilter) {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.STUDENT) {
            Student st = studentRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new ValidationException("Student profile not found."));
            return st.getClassId() != null ? timetableRepository.findByClass(st.getClassId()) : List.of();
        }
        if (current.getRole() == Role.TEACHER && classFilter == null) {
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new ValidationException("Teacher profile not found."));
            return timetableRepository.findByTeacher(teacher.getId());
        }
        return classFilter != null ? timetableRepository.findByClass(classFilter) : timetableRepository.findAllSorted();
    }

    public TimetableEntry addSlot(TimetableEntry entry) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        if (entry.getClassId() == null || entry.getSubjectId() == null || entry.getTeacherId() == null) {
            throw new ValidationException("Class, subject, and teacher are required.");
        }
        String day = ValidationUtil.requireNonBlank(entry.getDayOfWeek(), "Day of week").toUpperCase();
        String room = ValidationUtil.requireNonBlank(entry.getRoom(), "Room");
        LocalTime start = parseTime(entry.getStartTime(), "Start time");
        LocalTime end = parseTime(entry.getEndTime(), "End time");
        if (!end.isAfter(start)) {
            throw new ValidationException("End time must be after start time.");
        }

        List<TimetableEntry> sameDay = timetableRepository.findByDay(day);
        for (TimetableEntry existing : sameDay) {
            LocalTime exStart = parseTime(existing.getStartTime(), "Existing start");
            LocalTime exEnd = parseTime(existing.getEndTime(), "Existing end");
            boolean overlaps = start.isBefore(exEnd) && end.isAfter(exStart);
            if (!overlaps) {
                continue;
            }
            if (existing.getClassId().equals(entry.getClassId())) {
                throw new ValidationException("Schedule conflict: Class already has a session between "
                        + existing.getStartTime() + " and " + existing.getEndTime() + " on " + day + ".");
            }
            if (existing.getTeacherId().equals(entry.getTeacherId())) {
                throw new ValidationException("Schedule conflict: Teacher is already scheduled between "
                        + existing.getStartTime() + " and " + existing.getEndTime() + " on " + day + ".");
            }
            if (existing.getRoom() != null && existing.getRoom().equalsIgnoreCase(room)) {
                throw new ValidationException("Schedule conflict: Room '" + room + "' is occupied between "
                        + existing.getStartTime() + " and " + existing.getEndTime() + " on " + day + ".");
            }
        }

        ClassSection cs = classSectionRepository.findById(entry.getClassId())
                .orElseThrow(() -> new ValidationException("Class not found."));

        entry.setId(new ObjectId());
        entry.setDayOfWeek(day);
        entry.setRoom(room);
        entry.setAcademicYearId(cs.getAcademicYearId());
        entry.setDemo(SessionManager.getInstance().isDemoSession());
        entry.setCreatedAt(Instant.now());

        timetableRepository.insert(entry);
        auditLogService.log("ADD_TIMETABLE_SLOT", "TIMETABLE", cs.getName(),
                day + " " + entry.getStartTime() + "-" + entry.getEndTime() + " (" + room + ")");
        return entry;
    }

    public void deleteSlot(ObjectId id) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        timetableRepository.deleteById(id);
        auditLogService.log("DELETE_TIMETABLE_SLOT", "TIMETABLE", id.toHexString(), "Removed timetable slot");
    }

    private LocalTime parseTime(String timeStr, String label) {
        String clean = ValidationUtil.requireNonBlank(timeStr, label);
        try {
            return LocalTime.parse(clean);
        } catch (DateTimeParseException e) {
            throw new ValidationException(label + " must use HH:mm format (e.g. 09:00).");
        }
    }
}
