package com.edusphere.sms.service;

import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.model.GradingRule;
import com.edusphere.sms.model.Mark;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.ExamRepository;
import com.edusphere.sms.repository.MarkRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.SubjectRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.service.exception.AuthorizationException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Manages exams, marks entry, automatic grade/GPA calculation, rank lists, and report cards.
 */
public class ExamMarkService {

    private final ExamRepository examRepository;
    private final MarkRepository markRepository;
    private final StudentRepository studentRepository;
    private final SubjectRepository subjectRepository;
    private final ClassSectionRepository classSectionRepository;
    private final TeacherRepository teacherRepository;
    private final SettingsService settingsService;
    private final AuditLogService auditLogService;

    public ExamMarkService(ExamRepository examRepository,
                           MarkRepository markRepository,
                           StudentRepository studentRepository,
                           SubjectRepository subjectRepository,
                           ClassSectionRepository classSectionRepository,
                           TeacherRepository teacherRepository,
                           SettingsService settingsService,
                           AuditLogService auditLogService) {
        this.examRepository = examRepository;
        this.markRepository = markRepository;
        this.studentRepository = studentRepository;
        this.subjectRepository = subjectRepository;
        this.classSectionRepository = classSectionRepository;
        this.teacherRepository = teacherRepository;
        this.settingsService = settingsService;
        this.auditLogService = auditLogService;
    }

    public List<Exam> listExamsForCurrentUser() {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new ValidationException("Teacher profile not found."));
            List<ObjectId> classIds = classSectionRepository.findByTeacher(teacher.getId())
                    .stream().map(ClassSection::getId).toList();
            return examRepository.findByClassIds(classIds);
        }
        if (current.getRole() == Role.STUDENT) {
            Student st = studentRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new ValidationException("Student profile not found."));
            return st.getClassId() != null ? examRepository.findByClassIds(List.of(st.getClassId())) : List.of();
        }
        return examRepository.findAllSorted();
    }

    public Exam createExam(Exam exam) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        String name = ValidationUtil.requireNonBlank(exam.getName(), "Exam name");
        String type = ValidationUtil.requireNonBlank(exam.getExamType(), "Exam type");
        if (exam.getClassId() == null || exam.getExamDate() == null) {
            throw new ValidationException("Class and exam date are required.");
        }
        ValidationUtil.requireRange(exam.getMaxMarks(), 1.0, 1000.0, "Max marks");
        ValidationUtil.requireRange(exam.getPassingMarks(), 0.0, exam.getMaxMarks(), "Passing marks");

        ClassSection cs = classSectionRepository.findById(exam.getClassId())
                .orElseThrow(() -> new ValidationException("Class not found."));

        exam.setId(new ObjectId());
        exam.setName(name);
        exam.setExamType(type.toUpperCase());
        exam.setCourseId(cs.getCourseId());
        exam.setAcademicYearId(cs.getAcademicYearId());
        exam.setSemester(cs.getSemester());
        exam.setDemo(SessionManager.getInstance().isDemoSession());
        exam.setCreatedAt(Instant.now());
        examRepository.insert(exam);

        auditLogService.log("CREATE_EXAM", "EXAMS", name, "Created exam for class " + cs.getName());
        return exam;
    }

    public List<Mark> getMarksForExamAndSubject(ObjectId examId, ObjectId subjectId) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        return markRepository.findByExamAndSubject(examId, subjectId);
    }

    public List<Mark> getMarksForStudent(ObjectId studentId) {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.STUDENT) {
            Student self = studentRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Student profile not found."));
            if (!self.getId().equals(studentId)) {
                throw new AuthorizationException("Students can only view their own marks.");
            }
        }
        return markRepository.findByStudent(studentId);
    }

    public Mark saveMark(ObjectId examId, ObjectId subjectId, ObjectId studentId, double marksObtained, String remarks) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new ValidationException("Exam not found."));
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ValidationException("Subject not found."));
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ValidationException("Student not found."));

        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Teacher profile not found."));
            if (subject.getTeacherId() != null && !subject.getTeacherId().equals(teacher.getId())) {
                throw new AuthorizationException("You are not assigned to enter marks for " + subject.getName());
            }
        }

        double maxMarks = exam.getMaxMarks();
        ValidationUtil.requireRange(marksObtained, 0.0, maxMarks, "Marks obtained");

        double pct = Math.round(((marksObtained / maxMarks) * 100.0) * 100.0) / 100.0;
        GradingRule rule = resolveGradingRule(pct);

        Instant now = Instant.now();
        Mark mark = new Mark();
        mark.setStudentId(student.getId());
        mark.setExamId(exam.getId());
        mark.setSubjectId(subject.getId());
        mark.setClassId(exam.getClassId());
        mark.setMarksObtained(marksObtained);
        mark.setMaxMarks(maxMarks);
        mark.setPercentage(pct);
        mark.setGrade(rule.getGrade());
        mark.setGradePoint(rule.getGradePoint());
        mark.setEnteredByUserId(current.getId());
        mark.setRemarks(remarks != null ? remarks.trim() : "");
        mark.setDemo(SessionManager.getInstance().isDemoSession());
        mark.setCreatedAt(now);
        mark.setUpdatedAt(now);

        markRepository.upsertMark(mark);
        auditLogService.log("SAVE_MARK", "EXAMS", student.getRollNumber(),
                subject.getCode() + " (" + exam.getName() + "): " + marksObtained + "/" + maxMarks + " -> " + rule.getGrade());
        return mark;
    }

    public GradingRule resolveGradingRule(double percentage) {
        List<GradingRule> scale = settingsService.getSettings().getGradingScale();
        for (GradingRule rule : scale) {
            if (percentage >= rule.getMinPercentage() && percentage <= rule.getMaxPercentage()) {
                return rule;
            }
        }
        return new GradingRule("F", 0.0, 39.99, 0.0);
    }

    public List<RankEntry> getClassRankList(ObjectId examId) {
        SessionManager.getInstance().requireAuthenticated();
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new ValidationException("Exam not found."));
        List<Mark> examMarks = markRepository.findByExam(examId);
        List<Student> classStudents = studentRepository.findByClassId(exam.getClassId());
        Map<ObjectId, Student> studentMap = new HashMap<>();
        classStudents.forEach(s -> studentMap.put(s.getId(), s));

        Map<ObjectId, List<Mark>> byStudent = examMarks.stream()
                .collect(Collectors.groupingBy(Mark::getStudentId));

        List<RankEntry> entries = new ArrayList<>();
        for (Map.Entry<ObjectId, List<Mark>> entry : byStudent.entrySet()) {
            Student st = studentMap.get(entry.getKey());
            if (st == null) {
                continue;
            }
            List<Mark> list = entry.getValue();
            double totalObtained = list.stream().mapToDouble(Mark::getMarksObtained).sum();
            double totalMax = list.stream().mapToDouble(Mark::getMaxMarks).sum();
            double avgPct = totalMax > 0 ? Math.round(((totalObtained / totalMax) * 100.0) * 100.0) / 100.0 : 0.0;
            double gpa = Math.round(list.stream().mapToDouble(Mark::getGradePoint).average().orElse(0.0) * 100.0) / 100.0;
            entries.add(new RankEntry(0, st.getRollNumber(), st.getFullName(), totalObtained, totalMax, avgPct, gpa));
        }

        entries.sort(Comparator.comparingDouble(RankEntry::percentage).reversed());
        List<RankEntry> ranked = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            RankEntry e = entries.get(i);
            ranked.add(new RankEntry(i + 1, e.rollNumber(), e.studentName(),
                    e.totalObtained(), e.totalMax(), e.percentage(), e.gpa()));
        }
        return ranked;
    }

    public record RankEntry(int rank, String rollNumber, String studentName,
                            double totalObtained, double totalMax, double percentage, double gpa) {
    }
}
