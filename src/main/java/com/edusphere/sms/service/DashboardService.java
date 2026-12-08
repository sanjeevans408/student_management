package com.edusphere.sms.service;

import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.AttendanceStatus;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.Mark;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.AttendanceRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.DepartmentRepository;
import com.edusphere.sms.repository.LearnVideoRepository;
import com.edusphere.sms.repository.MarkRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.SubjectRepository;
import com.edusphere.sms.repository.TeacherRepository;
import org.bson.types.ObjectId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Aggregates role-specific KPI cards, charts, and profile/marks previews for Admin, Teacher, and Student dashboards.
 */
public class DashboardService {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final DepartmentRepository departmentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final SubjectRepository subjectRepository;
    private final AttendanceRepository attendanceRepository;
    private final MarkRepository markRepository;
    private final LearnVideoRepository learnVideoRepository;
    private final FeeService feeService;
    private final SettingsService settingsService;

    public DashboardService(StudentRepository studentRepository,
                            TeacherRepository teacherRepository,
                            DepartmentRepository departmentRepository,
                            ClassSectionRepository classSectionRepository,
                            SubjectRepository subjectRepository,
                            AttendanceRepository attendanceRepository,
                            MarkRepository markRepository,
                            LearnVideoRepository learnVideoRepository,
                            FeeService feeService,
                            SettingsService settingsService) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.departmentRepository = departmentRepository;
        this.classSectionRepository = classSectionRepository;
        this.subjectRepository = subjectRepository;
        this.attendanceRepository = attendanceRepository;
        this.markRepository = markRepository;
        this.learnVideoRepository = learnVideoRepository;
        this.feeService = feeService;
        this.settingsService = settingsService;
    }

    public DashboardSummary getSummary() {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        Role role = current.getRole();

        Map<ObjectId, String> subjectNames = new HashMap<>();
        subjectRepository.findAllSorted().forEach(s -> subjectNames.put(s.getId(), s.getCode() + " - " + s.getName()));

        Map<ObjectId, String> classNames = new HashMap<>();
        classSectionRepository.findAllSorted().forEach(c -> classNames.put(c.getId(), c.getName()));

        if (role == Role.STUDENT) {
            return buildStudentSummary(current, subjectNames, classNames);
        }
        if (role == Role.TEACHER) {
            return buildTeacherSummary(current, classNames);
        }
        return buildAdminSummary();
    }

    private DashboardSummary buildAdminSummary() {
        List<Student> students = studentRepository.findAll();
        long totalTeachers = teacherRepository.count(null);
        long totalClasses = classSectionRepository.count(null);
        List<Attendance> attendanceRecords = attendanceRepository.findAll();
        List<Mark> marks = markRepository.findAll();
        double pendingFees = feeService.calculateDuesForCurrentUser().stream()
                .mapToDouble(FeeService.StudentFeeDue::pendingAmount).sum();
        double avgAttendance = calculateAttendancePct(attendanceRecords);

        Map<ObjectId, String> deptNames = new LinkedHashMap<>();
        departmentRepository.findAllSorted().forEach(d -> deptNames.put(d.getId(), d.getName()));
        Map<String, Number> enrollmentByDept = new LinkedHashMap<>();
        for (Student s : students) {
            String dName = deptNames.getOrDefault(s.getDepartmentId(), "Unassigned");
            long prev = enrollmentByDept.getOrDefault(dName, 0L).longValue();
            enrollmentByDept.put(dName, prev + 1);
        }

        return new DashboardSummary(
                Role.ADMIN,
                List.of(
                        new KpiCard("Total Students", String.valueOf(students.size())),
                        new KpiCard("Teachers", String.valueOf(totalTeachers)),
                        new KpiCard("Classes", String.valueOf(totalClasses)),
                        new KpiCard("Avg Attendance", String.format("%.1f%%", avgAttendance)),
                        new KpiCard("Pending Fees", String.format("$%.0f", pendingFees))
                ),
                buildAttendanceTrend(attendanceRecords),
                buildGradeDistribution(marks),
                "Enrollment by Department",
                enrollmentByDept,
                null,
                List.of()
        );
    }

    private DashboardSummary buildTeacherSummary(User current, Map<ObjectId, String> classNames) {
        Teacher teacher = teacherRepository.findByUserId(current.getId()).orElse(null);
        List<ClassSection> myClasses = teacher != null
                ? classSectionRepository.findByTeacher(teacher.getId())
                : List.of();
        List<ObjectId> myClassIds = myClasses.stream().map(ClassSection::getId).toList();
        List<Student> myStudents = myClassIds.isEmpty() ? List.of() : studentRepository.findByClassIds(myClassIds);
        List<Subject> mySubjects = teacher != null ? subjectRepository.findByTeacher(teacher.getId()) : List.of();
        long myVideosCount = teacher != null ? learnVideoRepository.findByTeacherId(teacher.getId()).size() : 0;

        List<Attendance> myAttendance = new ArrayList<>();
        for (ObjectId classId : myClassIds) {
            myAttendance.addAll(attendanceRepository.findByClass(classId));
        }

        List<ObjectId> myStudentIds = myStudents.stream().map(Student::getId).toList();
        List<Mark> myStudentMarks = markRepository.findAll().stream()
                .filter(m -> myStudentIds.contains(m.getStudentId()))
                .toList();

        double threshold = settingsService.getSettings().getAttendanceThresholdPercent();
        Map<ObjectId, List<Attendance>> attByStudent = myAttendance.stream()
                .collect(Collectors.groupingBy(Attendance::getStudentId));
        long lowAlerts = myStudents.stream()
                .filter(st -> {
                    List<Attendance> recs = attByStudent.getOrDefault(st.getId(), List.of());
                    return !recs.isEmpty() && calculateAttendancePct(recs) < threshold;
                })
                .count();

        double avgAttendance = calculateAttendancePct(myAttendance);

        Map<String, Number> studentsPerClass = new LinkedHashMap<>();
        for (ClassSection cs : myClasses) {
            long count = myStudents.stream().filter(s -> cs.getId().equals(s.getClassId())).count();
            studentsPerClass.put(cs.getName(), count);
        }

        return new DashboardSummary(
                Role.TEACHER,
                List.of(
                        new KpiCard("My Students", String.valueOf(myStudents.size())),
                        new KpiCard("Assigned Classes", String.valueOf(myClasses.size())),
                        new KpiCard("Assigned Subjects", String.valueOf(mySubjects.size())),
                        new KpiCard("Class Attendance", String.format("%.1f%%", avgAttendance)),
                        new KpiCard("Low-Att Alerts / Videos", lowAlerts + " / " + myVideosCount)
                ),
                buildAttendanceTrend(myAttendance),
                buildGradeDistribution(myStudentMarks),
                "Students per Assigned Class",
                studentsPerClass,
                null,
                List.of()
        );
    }

    private DashboardSummary buildStudentSummary(User current,
                                                 Map<ObjectId, String> subjectNames,
                                                 Map<ObjectId, String> classNames) {
        Student self = studentRepository.findByUserId(current.getId()).orElse(null);
        List<Attendance> attendanceRecords = self != null ? attendanceRepository.findByStudent(self.getId()) : List.of();
        List<Mark> marks = self != null ? markRepository.findByStudent(self.getId()) : List.of();
        double pendingFees = feeService.calculateDuesForCurrentUser().stream()
                .mapToDouble(FeeService.StudentFeeDue::pendingAmount).sum();
        double avgAttendance = calculateAttendancePct(attendanceRecords);
        double gpa = marks.stream().mapToDouble(Mark::getGradePoint).average().orElse(0.0);

        ObjectId stuClassId = self != null ? self.getClassId() : null;
        long videosAvailable = learnVideoRepository.findAllSorted().stream()
                .filter(v -> v.getClassId() == null || v.getClassId().equals(stuClassId))
                .count();

        Map<String, Number> subjectScores = new LinkedHashMap<>();
        List<MarkPreview> markPreviews = new ArrayList<>();
        for (Mark m : marks) {
            String subName = subjectNames.getOrDefault(m.getSubjectId(), "Subject");
            subjectScores.put(subName, m.getPercentage());
            markPreviews.add(new MarkPreview(subName, m.getMarksObtained(), m.getMaxMarks(),
                    m.getPercentage(), m.getGrade(), m.getGradePoint()));
        }

        StudentProfileSummary profileSummary = self == null ? null : new StudentProfileSummary(
                self.getRollNumber(),
                self.getFullName(),
                classNames.getOrDefault(self.getClassId(), "Unassigned"),
                self.getEmail(),
                self.getPhone(),
                self.getAddress(),
                self.getGuardian() != null ? self.getGuardian().getName() + " (" + self.getGuardian().getPhone() + ")" : "N/A"
        );

        return new DashboardSummary(
                Role.STUDENT,
                List.of(
                        new KpiCard("My Attendance", String.format("%.1f%%", avgAttendance)),
                        new KpiCard("Cumulative GPA", String.format("%.2f", gpa)),
                        new KpiCard("Subjects Graded", String.valueOf(marks.size())),
                        new KpiCard("Pending Dues", String.format("$%.0f", pendingFees)),
                        new KpiCard("Learn Videos", String.valueOf(videosAvailable))
                ),
                buildAttendanceTrend(attendanceRecords),
                buildGradeDistribution(marks),
                "My Subject Performance (%)",
                subjectScores,
                profileSummary,
                markPreviews
        );
    }

    private Map<String, Double> buildAttendanceTrend(List<Attendance> attendanceRecords) {
        Map<LocalDate, List<Attendance>> byDate = new TreeMap<>(
                attendanceRecords.stream().filter(a -> a.getDate() != null)
                        .collect(Collectors.groupingBy(Attendance::getDate)));
        Map<String, Double> trend = new LinkedHashMap<>();
        for (var entry : byDate.entrySet()) {
            trend.put(entry.getKey().toString(), calculateAttendancePct(entry.getValue()));
        }
        return trend;
    }

    private Map<String, Long> buildGradeDistribution(List<Mark> marks) {
        Map<String, Long> gradeDistribution = new LinkedHashMap<>();
        for (Mark m : marks) {
            String g = m.getGrade() != null ? m.getGrade() : "N/A";
            gradeDistribution.merge(g, 1L, Long::sum);
        }
        return gradeDistribution;
    }

    private double calculateAttendancePct(List<Attendance> list) {
        if (list == null || list.isEmpty()) {
            return 100.0;
        }
        long present = list.stream()
                .filter(a -> a.getStatus() == AttendanceStatus.PRESENT
                        || a.getStatus() == AttendanceStatus.LATE
                        || a.getStatus() == AttendanceStatus.EXCUSED)
                .count();
        return Math.round(((double) present / list.size()) * 10000.0) / 100.0;
    }

    public record KpiCard(String label, String value) {
    }

    public record StudentProfileSummary(String rollNumber, String fullName, String className,
                                        String email, String phone, String address, String guardian) {
    }

    public record MarkPreview(String subject, double obtained, double max,
                              double percentage, String grade, double gradePoint) {
    }

    public record DashboardSummary(
            Role role,
            List<KpiCard> kpis,
            Map<String, Double> attendanceTrendByDate,
            Map<String, Long> gradeDistribution,
            String barChartTitle,
            Map<String, Number> barChartData,
            StudentProfileSummary studentProfile,
            List<MarkPreview> studentMarks
    ) {
    }
}
