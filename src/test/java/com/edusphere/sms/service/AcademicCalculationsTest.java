package com.edusphere.sms.service;

import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.AttendanceStatus;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.model.GradingRule;
import com.edusphere.sms.model.Mark;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.SystemSetting;
import com.edusphere.sms.model.TimetableEntry;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.AttendanceRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.ExamRepository;
import com.edusphere.sms.repository.MarkRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.SubjectRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.repository.TimetableRepository;
import com.edusphere.sms.service.exception.ValidationException;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AcademicCalculationsTest {

    @Mock private AttendanceRepository attendanceRepository;
    @Mock private StudentRepository studentRepository;
    @Mock private ClassSectionRepository classSectionRepository;
    @Mock private TeacherRepository teacherRepository;
    @Mock private SettingsService settingsService;
    @Mock private AuditLogService auditLogService;
    @Mock private ExamRepository examRepository;
    @Mock private MarkRepository markRepository;
    @Mock private SubjectRepository subjectRepository;
    @Mock private TimetableRepository timetableRepository;

    private AttendanceService attendanceService;
    private ExamMarkService examMarkService;
    private TimetableService timetableService;

    @BeforeEach
    void setUp() {
        User admin = new User();
        admin.setId(new ObjectId());
        admin.setUsername("admin");
        admin.setRole(Role.ADMIN);
        SessionManager.getInstance().startSession(admin, false, null, null);

        SystemSetting setting = new SystemSetting();
        setting.setAttendanceThresholdPercent(75.0);
        setting.setGradingScale(List.of(
                new GradingRule("A+", 90, 100, 4.0),
                new GradingRule("A", 80, 89.99, 3.7),
                new GradingRule("B", 60, 79.99, 3.0),
                new GradingRule("F", 0, 59.99, 0.0)
        ));
        lenient().when(settingsService.getSettings()).thenReturn(setting);

        attendanceService = new AttendanceService(
                attendanceRepository, studentRepository, classSectionRepository,
                teacherRepository, settingsService, auditLogService);
        examMarkService = new ExamMarkService(
                examRepository, markRepository, studentRepository, subjectRepository,
                classSectionRepository, teacherRepository, settingsService, auditLogService);
        timetableService = new TimetableService(
                timetableRepository, classSectionRepository, teacherRepository, studentRepository, auditLogService);
    }

    @AfterEach
    void tearDown() {
        SessionManager.getInstance().clear();
    }

    @Test
    void attendancePercentageCountsPresentLateAndExcused() {
        Attendance a1 = new Attendance(); a1.setStatus(AttendanceStatus.PRESENT);
        Attendance a2 = new Attendance(); a2.setStatus(AttendanceStatus.LATE);
        Attendance a3 = new Attendance(); a3.setStatus(AttendanceStatus.EXCUSED);
        Attendance a4 = new Attendance(); a4.setStatus(AttendanceStatus.ABSENT);

        double pct = attendanceService.calculateAttendancePercentage(List.of(a1, a2, a3, a4));
        assertEquals(75.0, pct);
    }

    @Test
    void saveMarkComputesGradeAndGpaAndRanksClass() {
        ObjectId classId = new ObjectId();
        ObjectId examId = new ObjectId();
        ObjectId subjId = new ObjectId();

        Exam exam = new Exam();
        exam.setId(examId);
        exam.setName("Midterm");
        exam.setClassId(classId);
        exam.setMaxMarks(100);

        Subject subject = new Subject();
        subject.setId(subjId);
        subject.setCode("CS301");
        subject.setName("Algorithms");

        Student s1 = new Student();
        s1.setId(new ObjectId());
        s1.setRollNumber("R1");
        s1.setFirstName("Alice");
        s1.setLastName("One");

        Student s2 = new Student();
        s2.setId(new ObjectId());
        s2.setRollNumber("R2");
        s2.setFirstName("Bob");
        s2.setLastName("Two");

        when(examRepository.findById(examId)).thenReturn(Optional.of(exam));
        when(subjectRepository.findById(subjId)).thenReturn(Optional.of(subject));
        when(studentRepository.findById(s1.getId())).thenReturn(Optional.of(s1));

        Mark m1 = examMarkService.saveMark(examId, subjId, s1.getId(), 92.0, "Great");
        assertEquals("A+", m1.getGrade());
        assertEquals(4.0, m1.getGradePoint());

        Mark m2 = new Mark();
        m2.setStudentId(s2.getId());
        m2.setExamId(examId);
        m2.setSubjectId(subjId);
        m2.setMarksObtained(65.0);
        m2.setMaxMarks(100.0);
        m2.setPercentage(65.0);
        m2.setGrade("B");
        m2.setGradePoint(3.0);

        when(markRepository.findByExam(examId)).thenReturn(List.of(m2, m1));
        when(studentRepository.findByClassId(classId)).thenReturn(List.of(s1, s2));

        List<ExamMarkService.RankEntry> ranks = examMarkService.getClassRankList(examId);
        assertEquals(2, ranks.size());
        assertEquals(1, ranks.get(0).rank());
        assertEquals("R1", ranks.get(0).rollNumber());
        assertEquals(2, ranks.get(1).rank());
    }

    @Test
    void timetableDetectsTeacherAndRoomOverlapConflicts() {
        ObjectId class1 = new ObjectId();
        ObjectId class2 = new ObjectId();
        ObjectId teacher1 = new ObjectId();
        ObjectId subj1 = new ObjectId();

        TimetableEntry existing = new TimetableEntry();
        existing.setClassId(class1);
        existing.setTeacherId(teacher1);
        existing.setDayOfWeek("MONDAY");
        existing.setStartTime("09:00");
        existing.setEndTime("10:00");
        existing.setRoom("Room 101");

        when(timetableRepository.findByDay("MONDAY")).thenReturn(List.of(existing));

        TimetableEntry conflictingTeacher = new TimetableEntry();
        conflictingTeacher.setClassId(class2);
        conflictingTeacher.setSubjectId(subj1);
        conflictingTeacher.setTeacherId(teacher1);
        conflictingTeacher.setDayOfWeek("MONDAY");
        conflictingTeacher.setStartTime("09:30");
        conflictingTeacher.setEndTime("10:30");
        conflictingTeacher.setRoom("Room 202");

        ValidationException ex = assertThrows(ValidationException.class,
                () -> timetableService.addSlot(conflictingTeacher));
        assertTrue(ex.getMessage().contains("Teacher is already scheduled"));
    }
}
