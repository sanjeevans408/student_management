package com.edusphere.sms.repository;

import com.edusphere.sms.model.AcademicYear;
import com.edusphere.sms.model.Announcement;
import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.AttendanceStatus;
import com.edusphere.sms.model.AuditLog;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Course;
import com.edusphere.sms.model.DemoSession;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.Enrollment;
import com.edusphere.sms.model.EnrollmentRecord;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.model.FeeStructure;
import com.edusphere.sms.model.GradingRule;
import com.edusphere.sms.model.Guardian;
import com.edusphere.sms.model.LearnVideo;
import com.edusphere.sms.model.Mark;
import com.edusphere.sms.model.Payment;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.SystemSetting;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.TimetableEntry;
import com.edusphere.sms.model.User;
import com.edusphere.sms.util.PasswordUtil;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * In-memory repository bundle and pre-seeded demo dataset used when MongoDB Atlas
 * is not configured or unreachable and the user launches Try Demo.
 */
public class InMemoryDemoStore {

    private static final Logger LOG = LoggerFactory.getLogger(InMemoryDemoStore.class);

    public final UserRepository userRepository;
    public final DemoSessionRepository demoSessionRepository;
    public final AuditLogRepository auditLogRepository;
    public final SystemSettingRepository systemSettingRepository;
    public final DepartmentRepository departmentRepository;
    public final CourseRepository courseRepository;
    public final SubjectRepository subjectRepository;
    public final AcademicYearRepository academicYearRepository;
    public final ClassSectionRepository classSectionRepository;
    public final EnrollmentRepository enrollmentRepository;
    public final TeacherRepository teacherRepository;
    public final StudentRepository studentRepository;
    public final AttendanceRepository attendanceRepository;
    public final ExamRepository examRepository;
    public final MarkRepository markRepository;
    public final TimetableRepository timetableRepository;
    public final FeeStructureRepository feeStructureRepository;
    public final PaymentRepository paymentRepository;
    public final AnnouncementRepository announcementRepository;
    public final LearnVideoRepository learnVideoRepository;

    private final Map<ObjectId, User> users = new ConcurrentHashMap<>();
    private final Map<ObjectId, DemoSession> demoSessions = new ConcurrentHashMap<>();
    private final Map<ObjectId, AuditLog> auditLogs = new ConcurrentHashMap<>();
    private final Map<ObjectId, SystemSetting> settings = new ConcurrentHashMap<>();
    private final Map<ObjectId, Department> departments = new ConcurrentHashMap<>();
    private final Map<ObjectId, Course> courses = new ConcurrentHashMap<>();
    private final Map<ObjectId, Subject> subjects = new ConcurrentHashMap<>();
    private final Map<ObjectId, AcademicYear> academicYears = new ConcurrentHashMap<>();
    private final Map<ObjectId, ClassSection> classes = new ConcurrentHashMap<>();
    private final Map<ObjectId, Enrollment> enrollments = new ConcurrentHashMap<>();
    private final Map<ObjectId, Teacher> teachers = new ConcurrentHashMap<>();
    private final Map<ObjectId, Student> students = new ConcurrentHashMap<>();
    private final Map<ObjectId, Attendance> attendances = new ConcurrentHashMap<>();
    private final Map<ObjectId, Exam> exams = new ConcurrentHashMap<>();
    private final Map<ObjectId, Mark> marks = new ConcurrentHashMap<>();
    private final Map<ObjectId, TimetableEntry> timetable = new ConcurrentHashMap<>();
    private final Map<ObjectId, FeeStructure> fees = new ConcurrentHashMap<>();
    private final Map<ObjectId, Payment> payments = new ConcurrentHashMap<>();
    private final Map<ObjectId, Announcement> announcements = new ConcurrentHashMap<>();
    private final Map<ObjectId, LearnVideo> learnVideos = new ConcurrentHashMap<>();

    public InMemoryDemoStore() {
        this.userRepository = buildUserRepo();
        this.demoSessionRepository = buildDemoSessionRepo();
        this.auditLogRepository = buildAuditLogRepo();
        this.systemSettingRepository = buildSystemSettingRepo();
        this.departmentRepository = buildDepartmentRepo();
        this.courseRepository = buildCourseRepo();
        this.subjectRepository = buildSubjectRepo();
        this.academicYearRepository = buildAcademicYearRepo();
        this.classSectionRepository = buildClassSectionRepo();
        this.enrollmentRepository = buildEnrollmentRepo();
        this.teacherRepository = buildTeacherRepo();
        this.studentRepository = buildStudentRepo();
        this.attendanceRepository = buildAttendanceRepo();
        this.examRepository = buildExamRepo();
        this.markRepository = buildMarkRepo();
        this.timetableRepository = buildTimetableRepo();
        this.feeStructureRepository = buildFeeStructureRepo();
        this.paymentRepository = buildPaymentRepo();
        this.announcementRepository = buildAnnouncementRepo();
        this.learnVideoRepository = buildLearnVideoRepo();

        seedDemoData();
        LOG.info("Initialized offline in-memory demo sandbox with seeded accounts and sample records.");
    }

    private static boolean containsIgnoreCase(String value, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        return value != null && value.toLowerCase().contains(query.trim().toLowerCase());
    }

    private <T> Optional<T> findOne(Map<ObjectId, T> map, ObjectId id) {
        return id == null ? Optional.empty() : Optional.ofNullable(map.get(id));
    }

    private <T> T insertItem(Map<ObjectId, T> map, T entity, Function<T, ObjectId> idGetter,
                             java.util.function.BiConsumer<T, ObjectId> idSetter) {
        ObjectId id = idGetter.apply(entity);
        if (id == null) {
            id = new ObjectId();
            idSetter.accept(entity, id);
        }
        map.put(id, entity);
        return entity;
    }

    private UserRepository buildUserRepo() {
        return new UserRepository() {
            @Override public Optional<User> findById(ObjectId id) { return findOne(users, id); }
            @Override public List<User> findAll() { return new ArrayList<>(users.values()); }
            @Override public long count(Bson f) { return users.size(); }
            @Override public User insert(User e) { return insertItem(users, e, User::getId, User::setId); }
            @Override public void replace(ObjectId id, User e) { users.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && users.remove(id) != null; }

            @Override
            public Optional<User> findByUsername(String username) {
                if (username == null || username.isBlank()) return Optional.empty();
                String clean = username.trim();
                return users.values().stream().filter(u -> clean.equals(u.getUsername())).findFirst();
            }

            @Override
            public List<User> search(String query, Role roleFilter) {
                return users.values().stream()
                        .filter(u -> roleFilter == null || u.getRole() == roleFilter)
                        .filter(u -> containsIgnoreCase(u.getUsername(), query)
                                || containsIgnoreCase(u.getFullName(), query)
                                || containsIgnoreCase(u.getEmail(), query))
                        .sorted(Comparator.comparing(User::getUsername, Comparator.nullsLast(String::compareTo)))
                        .toList();
            }

            @Override
            public void recordFailedAttempt(ObjectId userId, int newCount, boolean lock) {
                findOne(users, userId).ifPresent(u -> {
                    u.setFailedLoginAttempts(newCount);
                    u.setLocked(lock);
                    u.setUpdatedAt(Instant.now());
                });
            }

            @Override
            public void recordSuccessfulLogin(ObjectId userId) {
                findOne(users, userId).ifPresent(u -> {
                    u.setFailedLoginAttempts(0);
                    u.setLastLoginAt(Instant.now());
                    u.setUpdatedAt(Instant.now());
                });
            }

            @Override
            public void updatePassword(ObjectId userId, String passwordHash, boolean mustChangePassword) {
                findOne(users, userId).ifPresent(u -> {
                    u.setPasswordHash(passwordHash);
                    u.setMustChangePassword(mustChangePassword);
                    u.setUpdatedAt(Instant.now());
                });
            }

            @Override
            public void setLockState(ObjectId userId, boolean locked) {
                findOne(users, userId).ifPresent(u -> {
                    u.setLocked(locked);
                    u.setFailedLoginAttempts(locked ? 5 : 0);
                    u.setUpdatedAt(Instant.now());
                });
            }

            @Override
            public void setActiveState(ObjectId userId, boolean active) {
                findOne(users, userId).ifPresent(u -> {
                    u.setActive(active);
                    u.setUpdatedAt(Instant.now());
                });
            }
        };
    }

    private DemoSessionRepository buildDemoSessionRepo() {
        return new DemoSessionRepository() {
            @Override public Optional<DemoSession> findById(ObjectId id) { return findOne(demoSessions, id); }
            @Override public List<DemoSession> findAll() { return new ArrayList<>(demoSessions.values()); }
            @Override public long count(Bson f) { return demoSessions.size(); }
            @Override public DemoSession insert(DemoSession e) { return insertItem(demoSessions, e, DemoSession::getId, DemoSession::setId); }
            @Override public void replace(ObjectId id, DemoSession e) { demoSessions.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && demoSessions.remove(id) != null; }

            @Override
            public Optional<DemoSession> findActiveByToken(String token) {
                if (token == null || token.isBlank()) return Optional.empty();
                Instant now = Instant.now();
                return demoSessions.values().stream()
                        .filter(s -> token.equals(s.getSessionToken()) && s.getExpiresAt() != null && s.getExpiresAt().isAfter(now))
                        .findFirst();
            }

            @Override
            public void deleteByToken(String token) {
                if (token != null) {
                    demoSessions.values().removeIf(s -> token.equals(s.getSessionToken()));
                }
            }
        };
    }

    private AuditLogRepository buildAuditLogRepo() {
        return new AuditLogRepository() {
            @Override public Optional<AuditLog> findById(ObjectId id) { return findOne(auditLogs, id); }
            @Override public List<AuditLog> findAll() { return new ArrayList<>(auditLogs.values()); }
            @Override public long count(Bson f) { return auditLogs.size(); }
            @Override public AuditLog insert(AuditLog e) { return insertItem(auditLogs, e, AuditLog::getId, AuditLog::setId); }
            @Override public void replace(ObjectId id, AuditLog e) { auditLogs.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && auditLogs.remove(id) != null; }

            @Override
            public List<AuditLog> search(String usernameOrAction, String moduleFilter, Boolean demoOnly, int limit) {
                return auditLogs.values().stream()
                        .filter(a -> moduleFilter == null || moduleFilter.isBlank() || "ALL".equalsIgnoreCase(moduleFilter)
                                || moduleFilter.equalsIgnoreCase(a.getModule()))
                        .filter(a -> !Boolean.TRUE.equals(demoOnly) || a.isDemo())
                        .filter(a -> containsIgnoreCase(a.getUsername(), usernameOrAction)
                                || containsIgnoreCase(a.getAction(), usernameOrAction)
                                || containsIgnoreCase(a.getDetails(), usernameOrAction))
                        .sorted(Comparator.comparing(AuditLog::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())))
                        .limit(limit > 0 ? limit : 200)
                        .toList();
            }
        };
    }

    private SystemSettingRepository buildSystemSettingRepo() {
        return new SystemSettingRepository() {
            @Override public Optional<SystemSetting> findById(ObjectId id) { return findOne(settings, id); }
            @Override public List<SystemSetting> findAll() { return new ArrayList<>(settings.values()); }
            @Override public long count(Bson f) { return settings.size(); }
            @Override public SystemSetting insert(SystemSetting e) { return insertItem(settings, e, SystemSetting::getId, SystemSetting::setId); }
            @Override public void replace(ObjectId id, SystemSetting e) { settings.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && settings.remove(id) != null; }

            @Override
            public Optional<SystemSetting> findDefaultConfig() {
                return settings.values().stream().filter(s -> DEFAULT_KEY.equals(s.getKey())).findFirst();
            }

            @Override
            public void saveConfig(SystemSetting setting) {
                setting.setKey(DEFAULT_KEY);
                if (setting.getId() == null) setting.setId(new ObjectId());
                settings.clear();
                settings.put(setting.getId(), setting);
            }
        };
    }

    private DepartmentRepository buildDepartmentRepo() {
        return new DepartmentRepository() {
            @Override public Optional<Department> findById(ObjectId id) { return findOne(departments, id); }
            @Override public List<Department> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return departments.size(); }
            @Override public Department insert(Department e) { return insertItem(departments, e, Department::getId, Department::setId); }
            @Override public void replace(ObjectId id, Department e) { departments.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && departments.remove(id) != null; }

            @Override
            public Optional<Department> findByCode(String code) {
                if (code == null || code.isBlank()) return Optional.empty();
                return departments.values().stream().filter(d -> code.trim().equalsIgnoreCase(d.getCode())).findFirst();
            }

            @Override
            public List<Department> findAllSorted() {
                return departments.values().stream()
                        .sorted(Comparator.comparing(Department::getName, Comparator.nullsLast(String::compareTo)))
                        .toList();
            }
        };
    }

    private CourseRepository buildCourseRepo() {
        return new CourseRepository() {
            @Override public Optional<Course> findById(ObjectId id) { return findOne(courses, id); }
            @Override public List<Course> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return courses.size(); }
            @Override public Course insert(Course e) { return insertItem(courses, e, Course::getId, Course::setId); }
            @Override public void replace(ObjectId id, Course e) { courses.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && courses.remove(id) != null; }

            @Override
            public Optional<Course> findByCode(String code) {
                if (code == null || code.isBlank()) return Optional.empty();
                return courses.values().stream().filter(c -> code.trim().equalsIgnoreCase(c.getCode())).findFirst();
            }

            @Override
            public List<Course> findByDepartment(ObjectId departmentId) {
                return courses.values().stream().filter(c -> Objects.equals(c.getDepartmentId(), departmentId)).toList();
            }

            @Override
            public List<Course> findAllSorted() {
                return courses.values().stream()
                        .sorted(Comparator.comparing(Course::getName, Comparator.nullsLast(String::compareTo)))
                        .toList();
            }
        };
    }

    private SubjectRepository buildSubjectRepo() {
        return new SubjectRepository() {
            @Override public Optional<Subject> findById(ObjectId id) { return findOne(subjects, id); }
            @Override public List<Subject> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return subjects.size(); }
            @Override public Subject insert(Subject e) { return insertItem(subjects, e, Subject::getId, Subject::setId); }
            @Override public void replace(ObjectId id, Subject e) { subjects.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && subjects.remove(id) != null; }

            @Override
            public Optional<Subject> findByCode(String code) {
                if (code == null || code.isBlank()) return Optional.empty();
                return subjects.values().stream().filter(s -> code.trim().equalsIgnoreCase(s.getCode())).findFirst();
            }

            @Override
            public List<Subject> findByCourse(ObjectId courseId) {
                return subjects.values().stream().filter(s -> Objects.equals(s.getCourseId(), courseId)).toList();
            }

            @Override
            public List<Subject> findByTeacher(ObjectId teacherId) {
                return subjects.values().stream().filter(s -> Objects.equals(s.getTeacherId(), teacherId)).toList();
            }

            @Override
            public List<Subject> findAllSorted() {
                return subjects.values().stream()
                        .sorted(Comparator.comparing(Subject::getCode, Comparator.nullsLast(String::compareTo)))
                        .toList();
            }
        };
    }

    private AcademicYearRepository buildAcademicYearRepo() {
        return new AcademicYearRepository() {
            @Override public Optional<AcademicYear> findById(ObjectId id) { return findOne(academicYears, id); }
            @Override public List<AcademicYear> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return academicYears.size(); }
            @Override public AcademicYear insert(AcademicYear e) { return insertItem(academicYears, e, AcademicYear::getId, AcademicYear::setId); }
            @Override public void replace(ObjectId id, AcademicYear e) { academicYears.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && academicYears.remove(id) != null; }

            @Override
            public Optional<AcademicYear> findByName(String name) {
                if (name == null || name.isBlank()) return Optional.empty();
                return academicYears.values().stream().filter(y -> name.trim().equals(y.getName())).findFirst();
            }

            @Override
            public Optional<AcademicYear> findCurrent() {
                return academicYears.values().stream().filter(AcademicYear::isCurrent).findFirst();
            }

            @Override
            public void markCurrent(ObjectId academicYearId) {
                academicYears.values().forEach(y -> y.setCurrent(y.getId().equals(academicYearId)));
            }

            @Override
            public List<AcademicYear> findAllSorted() {
                return academicYears.values().stream()
                        .sorted(Comparator.comparing(AcademicYear::getStartDate, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
    }

    private ClassSectionRepository buildClassSectionRepo() {
        return new ClassSectionRepository() {
            @Override public Optional<ClassSection> findById(ObjectId id) { return findOne(classes, id); }
            @Override public List<ClassSection> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return classes.size(); }
            @Override public ClassSection insert(ClassSection e) { return insertItem(classes, e, ClassSection::getId, ClassSection::setId); }
            @Override public void replace(ObjectId id, ClassSection e) { classes.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && classes.remove(id) != null; }

            @Override
            public List<ClassSection> findByTeacher(ObjectId teacherId) {
                return classes.values().stream().filter(c -> Objects.equals(c.getClassTeacherId(), teacherId))
                        .sorted(Comparator.comparing(ClassSection::getName)).toList();
            }

            @Override
            public List<ClassSection> findByIds(List<ObjectId> ids) {
                if (ids == null || ids.isEmpty()) return List.of();
                return classes.values().stream().filter(c -> ids.contains(c.getId())).toList();
            }

            @Override
            public List<ClassSection> findAllSorted() {
                return classes.values().stream()
                        .sorted(Comparator.comparing(ClassSection::getName, Comparator.nullsLast(String::compareTo)))
                        .toList();
            }
        };
    }

    private EnrollmentRepository buildEnrollmentRepo() {
        return new EnrollmentRepository() {
            @Override public Optional<Enrollment> findById(ObjectId id) { return findOne(enrollments, id); }
            @Override public List<Enrollment> findAll() { return new ArrayList<>(enrollments.values()); }
            @Override public long count(Bson f) { return enrollments.size(); }
            @Override public Enrollment insert(Enrollment e) { return insertItem(enrollments, e, Enrollment::getId, Enrollment::setId); }
            @Override public void replace(ObjectId id, Enrollment e) { enrollments.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && enrollments.remove(id) != null; }

            @Override
            public List<Enrollment> findByStudent(ObjectId studentId) {
                return enrollments.values().stream().filter(e -> Objects.equals(e.getStudentId(), studentId)).toList();
            }

            @Override
            public List<Enrollment> findByClass(ObjectId classId) {
                return enrollments.values().stream().filter(e -> Objects.equals(e.getClassId(), classId)).toList();
            }
        };
    }

    private TeacherRepository buildTeacherRepo() {
        return new TeacherRepository() {
            @Override public Optional<Teacher> findById(ObjectId id) { return findOne(teachers, id); }
            @Override public List<Teacher> findAll() { return new ArrayList<>(teachers.values()); }
            @Override public long count(Bson f) { return teachers.size(); }
            @Override public Teacher insert(Teacher e) { return insertItem(teachers, e, Teacher::getId, Teacher::setId); }
            @Override public void replace(ObjectId id, Teacher e) { teachers.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && teachers.remove(id) != null; }

            @Override
            public Optional<Teacher> findByUserId(ObjectId userId) {
                return teachers.values().stream().filter(t -> Objects.equals(t.getUserId(), userId)).findFirst();
            }

            @Override
            public Optional<Teacher> findByEmployeeId(String employeeId) {
                if (employeeId == null || employeeId.isBlank()) return Optional.empty();
                return teachers.values().stream().filter(t -> employeeId.trim().equals(t.getEmployeeId())).findFirst();
            }

            @Override
            public List<Teacher> search(String query, ObjectId departmentId) {
                return teachers.values().stream()
                        .filter(t -> departmentId == null || departmentId.equals(t.getDepartmentId()))
                        .filter(t -> containsIgnoreCase(t.getEmployeeId(), query)
                                || containsIgnoreCase(t.getFirstName(), query)
                                || containsIgnoreCase(t.getLastName(), query)
                                || containsIgnoreCase(t.getEmail(), query)
                                || containsIgnoreCase(t.getSpecialization(), query))
                        .sorted(Comparator.comparing(Teacher::getFirstName, Comparator.nullsLast(String::compareTo)))
                        .toList();
            }
        };
    }

    private StudentRepository buildStudentRepo() {
        return new StudentRepository() {
            @Override public Optional<Student> findById(ObjectId id) { return findOne(students, id); }
            @Override public List<Student> findAll() { return new ArrayList<>(students.values()); }
            @Override public long count(Bson f) { return students.size(); }
            @Override public Student insert(Student e) { return insertItem(students, e, Student::getId, Student::setId); }
            @Override public void replace(ObjectId id, Student e) { students.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && students.remove(id) != null; }

            @Override
            public Optional<Student> findByUserId(ObjectId userId) {
                return students.values().stream().filter(s -> Objects.equals(s.getUserId(), userId)).findFirst();
            }

            @Override
            public Optional<Student> findByRollNumber(String rollNumber) {
                if (rollNumber == null || rollNumber.isBlank()) return Optional.empty();
                return students.values().stream().filter(s -> rollNumber.trim().equals(s.getRollNumber())).findFirst();
            }

            @Override
            public List<Student> findByClassId(ObjectId classId) {
                return students.values().stream().filter(s -> Objects.equals(s.getClassId(), classId))
                        .sorted(Comparator.comparing(Student::getRollNumber)).toList();
            }

            @Override
            public List<Student> findByClassIds(List<ObjectId> classIds) {
                if (classIds == null || classIds.isEmpty()) return List.of();
                return students.values().stream().filter(s -> classIds.contains(s.getClassId()))
                        .sorted(Comparator.comparing(Student::getRollNumber)).toList();
            }

            @Override
            public List<Student> search(String query, ObjectId departmentId, ObjectId courseId, ObjectId classId, Boolean activeOnly) {
                return students.values().stream()
                        .filter(s -> departmentId == null || departmentId.equals(s.getDepartmentId()))
                        .filter(s -> courseId == null || courseId.equals(s.getCourseId()))
                        .filter(s -> classId == null || classId.equals(s.getClassId()))
                        .filter(s -> !Boolean.TRUE.equals(activeOnly) || s.isActive())
                        .filter(s -> containsIgnoreCase(s.getRollNumber(), query)
                                || containsIgnoreCase(s.getFirstName(), query)
                                || containsIgnoreCase(s.getLastName(), query)
                                || containsIgnoreCase(s.getEmail(), query)
                                || containsIgnoreCase(s.getPhone(), query))
                        .sorted(Comparator.comparing(Student::getRollNumber, Comparator.nullsLast(String::compareTo)))
                        .toList();
            }
        };
    }

    private AttendanceRepository buildAttendanceRepo() {
        return new AttendanceRepository() {
            @Override public Optional<Attendance> findById(ObjectId id) { return findOne(attendances, id); }
            @Override public List<Attendance> findAll() { return new ArrayList<>(attendances.values()); }
            @Override public long count(Bson f) { return attendances.size(); }
            @Override public Attendance insert(Attendance e) { return insertItem(attendances, e, Attendance::getId, Attendance::setId); }
            @Override public void replace(ObjectId id, Attendance e) { attendances.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && attendances.remove(id) != null; }

            @Override
            public void upsertAttendance(Attendance attendance) {
                Optional<Attendance> existing = attendances.values().stream()
                        .filter(a -> Objects.equals(a.getStudentId(), attendance.getStudentId())
                                && Objects.equals(a.getDate(), attendance.getDate())
                                && Objects.equals(a.getSubjectId(), attendance.getSubjectId()))
                        .findFirst();
                if (existing.isPresent()) {
                    attendance.setId(existing.get().getId());
                    attendance.setCreatedAt(existing.get().getCreatedAt());
                } else if (attendance.getId() == null) {
                    attendance.setId(new ObjectId());
                }
                attendances.put(attendance.getId(), attendance);
            }

            @Override
            public List<Attendance> findByClassAndDate(ObjectId classId, LocalDate date, ObjectId subjectId) {
                return attendances.values().stream()
                        .filter(a -> Objects.equals(a.getClassId(), classId) && Objects.equals(a.getDate(), date))
                        .filter(a -> subjectId == null || subjectId.equals(a.getSubjectId()))
                        .toList();
            }

            @Override
            public List<Attendance> findByStudent(ObjectId studentId) {
                return attendances.values().stream()
                        .filter(a -> Objects.equals(a.getStudentId(), studentId))
                        .sorted(Comparator.comparing(Attendance::getDate, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }

            @Override
            public List<Attendance> findByClass(ObjectId classId) {
                return attendances.values().stream()
                        .filter(a -> Objects.equals(a.getClassId(), classId))
                        .sorted(Comparator.comparing(Attendance::getDate, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
    }

    private ExamRepository buildExamRepo() {
        return new ExamRepository() {
            @Override public Optional<Exam> findById(ObjectId id) { return findOne(exams, id); }
            @Override public List<Exam> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return exams.size(); }
            @Override public Exam insert(Exam e) { return insertItem(exams, e, Exam::getId, Exam::setId); }
            @Override public void replace(ObjectId id, Exam e) { exams.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && exams.remove(id) != null; }

            @Override
            public List<Exam> findByClassIds(List<ObjectId> classIds) {
                if (classIds == null || classIds.isEmpty()) return List.of();
                return exams.values().stream().filter(e -> classIds.contains(e.getClassId()))
                        .sorted(Comparator.comparing(Exam::getExamDate, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
            }

            @Override
            public List<Exam> findAllSorted() {
                return exams.values().stream()
                        .sorted(Comparator.comparing(Exam::getExamDate, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
    }

    private MarkRepository buildMarkRepo() {
        return new MarkRepository() {
            @Override public Optional<Mark> findById(ObjectId id) { return findOne(marks, id); }
            @Override public List<Mark> findAll() { return new ArrayList<>(marks.values()); }
            @Override public long count(Bson f) { return marks.size(); }
            @Override public Mark insert(Mark e) { return insertItem(marks, e, Mark::getId, Mark::setId); }
            @Override public void replace(ObjectId id, Mark e) { marks.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && marks.remove(id) != null; }

            @Override
            public void upsertMark(Mark mark) {
                Optional<Mark> existing = marks.values().stream()
                        .filter(m -> Objects.equals(m.getStudentId(), mark.getStudentId())
                                && Objects.equals(m.getExamId(), mark.getExamId())
                                && Objects.equals(m.getSubjectId(), mark.getSubjectId()))
                        .findFirst();
                if (existing.isPresent()) {
                    mark.setId(existing.get().getId());
                    mark.setCreatedAt(existing.get().getCreatedAt());
                } else if (mark.getId() == null) {
                    mark.setId(new ObjectId());
                }
                marks.put(mark.getId(), mark);
            }

            @Override
            public List<Mark> findByStudent(ObjectId studentId) {
                return marks.values().stream().filter(m -> Objects.equals(m.getStudentId(), studentId)).toList();
            }

            @Override
            public List<Mark> findByExam(ObjectId examId) {
                return marks.values().stream().filter(m -> Objects.equals(m.getExamId(), examId))
                        .sorted(Comparator.comparingDouble(Mark::getPercentage).reversed()).toList();
            }

            @Override
            public List<Mark> findByExamAndSubject(ObjectId examId, ObjectId subjectId) {
                return marks.values().stream()
                        .filter(m -> Objects.equals(m.getExamId(), examId) && Objects.equals(m.getSubjectId(), subjectId))
                        .sorted(Comparator.comparingDouble(Mark::getMarksObtained).reversed()).toList();
            }
        };
    }

    private TimetableRepository buildTimetableRepo() {
        return new TimetableRepository() {
            @Override public Optional<TimetableEntry> findById(ObjectId id) { return findOne(timetable, id); }
            @Override public List<TimetableEntry> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return timetable.size(); }
            @Override public TimetableEntry insert(TimetableEntry e) { return insertItem(timetable, e, TimetableEntry::getId, TimetableEntry::setId); }
            @Override public void replace(ObjectId id, TimetableEntry e) { timetable.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && timetable.remove(id) != null; }

            @Override
            public List<TimetableEntry> findByClass(ObjectId classId) {
                return timetable.values().stream().filter(t -> Objects.equals(t.getClassId(), classId))
                        .sorted(Comparator.comparing(TimetableEntry::getDayOfWeek).thenComparing(TimetableEntry::getStartTime)).toList();
            }

            @Override
            public List<TimetableEntry> findByTeacher(ObjectId teacherId) {
                return timetable.values().stream().filter(t -> Objects.equals(t.getTeacherId(), teacherId))
                        .sorted(Comparator.comparing(TimetableEntry::getDayOfWeek).thenComparing(TimetableEntry::getStartTime)).toList();
            }

            @Override
            public List<TimetableEntry> findByDay(String dayOfWeek) {
                return timetable.values().stream().filter(t -> dayOfWeek != null && dayOfWeek.equalsIgnoreCase(t.getDayOfWeek()))
                        .sorted(Comparator.comparing(TimetableEntry::getStartTime)).toList();
            }

            @Override
            public List<TimetableEntry> findAllSorted() {
                return timetable.values().stream()
                        .sorted(Comparator.comparing(TimetableEntry::getDayOfWeek).thenComparing(TimetableEntry::getStartTime))
                        .toList();
            }
        };
    }

    private FeeStructureRepository buildFeeStructureRepo() {
        return new FeeStructureRepository() {
            @Override public Optional<FeeStructure> findById(ObjectId id) { return findOne(fees, id); }
            @Override public List<FeeStructure> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return fees.size(); }
            @Override public FeeStructure insert(FeeStructure e) { return insertItem(fees, e, FeeStructure::getId, FeeStructure::setId); }
            @Override public void replace(ObjectId id, FeeStructure e) { fees.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && fees.remove(id) != null; }

            @Override
            public List<FeeStructure> findByCourse(ObjectId courseId) {
                return fees.values().stream().filter(f -> Objects.equals(f.getCourseId(), courseId)).toList();
            }

            @Override
            public List<FeeStructure> findAllSorted() {
                return fees.values().stream()
                        .sorted(Comparator.comparing(FeeStructure::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
    }

    private PaymentRepository buildPaymentRepo() {
        return new PaymentRepository() {
            @Override public Optional<Payment> findById(ObjectId id) { return findOne(payments, id); }
            @Override public List<Payment> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return payments.size(); }
            @Override public Payment insert(Payment e) { return insertItem(payments, e, Payment::getId, Payment::setId); }
            @Override public void replace(ObjectId id, Payment e) { payments.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && payments.remove(id) != null; }

            @Override
            public List<Payment> findByStudent(ObjectId studentId) {
                return payments.values().stream().filter(p -> Objects.equals(p.getStudentId(), studentId))
                        .sorted(Comparator.comparing(Payment::getPaidAt, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
            }

            @Override
            public List<Payment> findAllSorted() {
                return payments.values().stream()
                        .sorted(Comparator.comparing(Payment::getPaidAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
    }

    private AnnouncementRepository buildAnnouncementRepo() {
        return new AnnouncementRepository() {
            @Override public Optional<Announcement> findById(ObjectId id) { return findOne(announcements, id); }
            @Override public List<Announcement> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return announcements.size(); }
            @Override public Announcement insert(Announcement e) { return insertItem(announcements, e, Announcement::getId, Announcement::setId); }
            @Override public void replace(ObjectId id, Announcement e) { announcements.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && announcements.remove(id) != null; }

            @Override
            public List<Announcement> findAllSorted() {
                return announcements.values().stream()
                        .sorted(Comparator.comparing(Announcement::isPinned).reversed()
                                .thenComparing(Announcement::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
    }

    private LearnVideoRepository buildLearnVideoRepo() {
        return new LearnVideoRepository() {
            @Override public Optional<LearnVideo> findById(ObjectId id) { return findOne(learnVideos, id); }
            @Override public List<LearnVideo> findAll() { return findAllSorted(); }
            @Override public long count(Bson f) { return learnVideos.size(); }
            @Override public LearnVideo insert(LearnVideo e) { return insertItem(learnVideos, e, LearnVideo::getId, LearnVideo::setId); }
            @Override public void replace(ObjectId id, LearnVideo e) { learnVideos.put(id, e); }
            @Override public boolean deleteById(ObjectId id) { return id != null && learnVideos.remove(id) != null; }

            @Override
            public List<LearnVideo> findByClassId(ObjectId classId) {
                return learnVideos.values().stream()
                        .filter(v -> Objects.equals(v.getClassId(), classId))
                        .sorted(Comparator.comparing(LearnVideo::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }

            @Override
            public List<LearnVideo> findByTeacherId(ObjectId teacherId) {
                return learnVideos.values().stream()
                        .filter(v -> Objects.equals(v.getTeacherId(), teacherId))
                        .sorted(Comparator.comparing(LearnVideo::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }

            @Override
            public List<LearnVideo> findAllSorted() {
                return learnVideos.values().stream()
                        .sorted(Comparator.comparing(LearnVideo::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList();
            }
        };
    }

    private void seedDemoData() {
        Instant now = Instant.now();

        SystemSetting setting = new SystemSetting();
        setting.setId(new ObjectId());
        setting.setKey(SystemSettingRepository.DEFAULT_KEY);
        setting.setInstitutionName("EduSphere Institute of Technology");
        setting.setAttendanceThresholdPercent(75.0);
        setting.setMaxLoginAttempts(5);
        setting.setGradingScale(List.of(
                new GradingRule("A+", 90.0, 100.0, 4.0),
                new GradingRule("A", 80.0, 89.99, 3.7),
                new GradingRule("B+", 70.0, 79.99, 3.3),
                new GradingRule("B", 60.0, 69.99, 3.0),
                new GradingRule("C", 50.0, 59.99, 2.0),
                new GradingRule("D", 40.0, 49.99, 1.0),
                new GradingRule("F", 0.0, 39.99, 0.0)
        ));
        setting.setUpdatedBy("SYSTEM");
        setting.setUpdatedAt(now);
        systemSettingRepository.saveConfig(setting);

        AcademicYear ay = new AcademicYear();
        ay.setId(new ObjectId());
        ay.setName("2026-2027");
        ay.setStartDate(LocalDate.of(2026, 8, 1));
        ay.setEndDate(LocalDate.of(2027, 5, 31));
        ay.setCurrent(true);
        ay.setActive(true);
        academicYearRepository.insert(ay);

        Department csDept = createDept("CS", "Computer Science & Engineering", "Software Engineering, AI, and Data Systems", now);
        Department baDept = createDept("BA", "Business Administration", "Management, Finance, and Analytics", now);
        departmentRepository.insert(csDept);
        departmentRepository.insert(baDept);

        Course bscCs = createCourse("BSC-CS", "B.Sc. Computer Science", csDept.getId(), 8, 120, now);
        Course bba = createCourse("BBA", "Bachelor of Business Administration", baDept.getId(), 6, 96, now);
        courseRepository.insert(bscCs);
        courseRepository.insert(bba);

        User demoAdmin = createUser("demo.admin", "Admin@123", "demo.admin@edusphere.edu", "Morgan Vance (Demo Admin)", Role.ADMIN, now);
        User demoTeacherUser = createUser("demo.teacher", "Teacher@123", "demo.teacher@edusphere.edu", "Dr. Elena Carter", Role.TEACHER, now);
        User demoStudentUser = createUser("demo.student", "Student@123", "demo.student@edusphere.edu", "Alex Rivera", Role.STUDENT, now);
        userRepository.insert(demoAdmin);
        userRepository.insert(demoTeacherUser);
        userRepository.insert(demoStudentUser);

        Subject subDsa = createSubject("CS301", "Data Structures & Algorithms", bscCs.getId(), csDept.getId(), 3, 4, now);
        Subject subDbms = createSubject("CS302", "Database Management Systems", bscCs.getId(), csDept.getId(), 3, 4, now);
        Subject subSe = createSubject("CS303", "Software Architecture", bscCs.getId(), csDept.getId(), 3, 3, now);
        Subject subMgmt = createSubject("BA201", "Organizational Behavior", bba.getId(), baDept.getId(), 2, 3, now);

        Teacher demoTeacher = new Teacher();
        demoTeacher.setId(new ObjectId());
        demoTeacher.setUserId(demoTeacherUser.getId());
        demoTeacher.setEmployeeId("TCH-DEMO-01");
        demoTeacher.setFirstName("Elena");
        demoTeacher.setLastName("Carter");
        demoTeacher.setEmail("demo.teacher@edusphere.edu");
        demoTeacher.setPhone("+1-555-0140");
        demoTeacher.setDepartmentId(csDept.getId());
        demoTeacher.setQualification("Ph.D. in Computer Science");
        demoTeacher.setSpecialization("Distributed Databases & Algorithms");
        demoTeacher.setAssignedSubjectIds(List.of(subDsa.getId(), subDbms.getId(), subSe.getId()));
        demoTeacher.setJoiningDate(LocalDate.of(2022, 9, 1));
        demoTeacher.setDemo(true);
        demoTeacher.setActive(true);
        demoTeacher.setCreatedAt(now);
        demoTeacher.setUpdatedAt(now);
        teacherRepository.insert(demoTeacher);

        subDsa.setTeacherId(demoTeacher.getId());
        subDbms.setTeacherId(demoTeacher.getId());
        subSe.setTeacherId(demoTeacher.getId());
        subjectRepository.insert(subDsa);
        subjectRepository.insert(subDbms);
        subjectRepository.insert(subSe);
        subjectRepository.insert(subMgmt);

        ClassSection classA = createClass("CS-3A", bscCs.getId(), csDept.getId(), ay.getId(), 3, "A", demoTeacher.getId(), 40, now);
        ClassSection classB = createClass("CS-3B", bscCs.getId(), csDept.getId(), ay.getId(), 3, "B", demoTeacher.getId(), 40, now);
        classSectionRepository.insert(classA);
        classSectionRepository.insert(classB);

        String[][] sampleNames = {
                {"Alex", "Rivera", "Male"}, {"Maya", "Lin", "Female"},
                {"Liam", "O'Connor", "Male"}, {"Sofia", "Patel", "Female"},
                {"Noah", "Kim", "Male"}, {"Chloe", "Bennett", "Female"},
                {"Ethan", "Morales", "Male"}, {"Zara", "Hassan", "Female"},
                {"Lucas", "Wright", "Male"}, {"Aria", "Nakamura", "Female"},
                {"Mason", "Brooks", "Male"}, {"Nadia", "Kowalski", "Female"},
                {"Oliver", "Singh", "Male"}, {"Hannah", "Alvarez", "Female"},
                {"Caleb", "Foster", "Male"}, {"Emma", "Johansson", "Female"}
        };

        List<Student> stuList = new ArrayList<>();
        for (int i = 0; i < sampleNames.length; i++) {
            ClassSection targetClass = i < 8 ? classA : classB;
            String first = sampleNames[i][0];
            String last = sampleNames[i][1];
            String gender = sampleNames[i][2];
            String roll = String.format("CS2026-%03d", i + 1);

            ObjectId linkedUserId;
            if (i == 0) {
                linkedUserId = demoStudentUser.getId();
            } else {
                User stuUser = createUser("demo.stu." + (i + 1), "Student@123",
                        (first + "." + last + "@student.edusphere.edu").toLowerCase().replace("'", ""),
                        first + " " + last, Role.STUDENT, now);
                userRepository.insert(stuUser);
                linkedUserId = stuUser.getId();
            }

            Student st = new Student();
            st.setId(new ObjectId());
            st.setUserId(linkedUserId);
            st.setRollNumber(roll);
            st.setFirstName(first);
            st.setLastName(last);
            st.setEmail(i == 0 ? "demo.student@edusphere.edu"
                    : (first + "." + last + "@student.edusphere.edu").toLowerCase().replace("'", ""));
            st.setPhone(String.format("+1-555-02%02d", i + 10));
            st.setDateOfBirth(LocalDate.of(2005, (i % 12) + 1, (i % 25) + 1));
            st.setGender(gender);
            st.setAddress((100 + i * 7) + " Campus Drive, Tech Park");
            st.setDepartmentId(csDept.getId());
            st.setCourseId(bscCs.getId());
            st.setClassId(targetClass.getId());
            st.setAcademicYearId(ay.getId());
            st.setGuardian(new Guardian(last + " Guardian", "Parent",
                    String.format("+1-555-08%02d", i + 10),
                    "guardian." + last.toLowerCase().replace("'", "") + "@mail.com",
                    (100 + i * 7) + " Campus Drive, Tech Park"));
            st.setEnrollmentHistory(List.of(
                    new EnrollmentRecord(ay.getName(), bscCs.getName(), targetClass.getName(), 3, "ACTIVE", LocalDate.of(2026, 8, 5))));
            st.setDemo(true);
            st.setActive(true);
            st.setCreatedAt(now);
            st.setUpdatedAt(now);
            studentRepository.insert(st);
            stuList.add(st);

            Enrollment en = new Enrollment();
            en.setId(new ObjectId());
            en.setStudentId(st.getId());
            en.setClassId(targetClass.getId());
            en.setCourseId(bscCs.getId());
            en.setAcademicYearId(ay.getId());
            en.setSemester(3);
            en.setEnrolledDate(LocalDate.of(2026, 8, 5));
            en.setStatus("ACTIVE");
            en.setDemo(true);
            enrollmentRepository.insert(en);
        }

        LocalDate baseDate = LocalDate.now().minusDays(12);
        for (int day = 0; day < 10; day++) {
            LocalDate date = baseDate.plusDays(day);
            for (int i = 0; i < stuList.size(); i++) {
                Student st = stuList.get(i);
                Attendance att = new Attendance();
                att.setId(new ObjectId());
                att.setStudentId(st.getId());
                att.setClassId(st.getClassId());
                att.setSubjectId(day % 2 == 0 ? subDsa.getId() : subDbms.getId());
                att.setDate(date);
                AttendanceStatus status;
                if (i == 0) {
                    status = (day == 4) ? AttendanceStatus.LATE : AttendanceStatus.PRESENT;
                } else if (i % 5 == 0 && day >= 6) {
                    status = AttendanceStatus.ABSENT;
                } else if ((i + day) % 7 == 0) {
                    status = AttendanceStatus.ABSENT;
                } else {
                    status = AttendanceStatus.PRESENT;
                }
                att.setStatus(status);
                att.setMarkedByUserId(demoTeacherUser.getId());
                att.setRemarks(status == AttendanceStatus.LATE ? "Arrived 5 mins late" : "");
                att.setDemo(true);
                att.setCreatedAt(now);
                att.setUpdatedAt(now);
                attendanceRepository.insert(att);
            }
        }

        Exam midtermA = createExam("Midterm Examination 2026", "MIDTERM", bscCs.getId(), classA.getId(), ay.getId(), 3, LocalDate.now().minusDays(15), 100, 40, now);
        Exam midtermB = createExam("Midterm Examination 2026", "MIDTERM", bscCs.getId(), classB.getId(), ay.getId(), 3, LocalDate.now().minusDays(15), 100, 40, now);
        examRepository.insert(midtermA);
        examRepository.insert(midtermB);

        List<Subject> csSubjects = List.of(subDsa, subDbms, subSe);
        for (int i = 0; i < stuList.size(); i++) {
            Student st = stuList.get(i);
            Exam exam = i < 8 ? midtermA : midtermB;
            for (int sIdx = 0; sIdx < csSubjects.size(); sIdx++) {
                Subject subj = csSubjects.get(sIdx);
                double score = Math.min(98.0, 66.0 + ((i * 5 + sIdx * 7) % 31));
                if (i == 0) {
                    score = switch (sIdx) {
                        case 0 -> 92.0;
                        case 1 -> 88.0;
                        default -> 85.0;
                    };
                }
                markRepository.insert(buildMark(st.getId(), exam.getId(), subj.getId(), st.getClassId(), score, 100.0, demoTeacherUser.getId(), now));
            }
        }

        List<TimetableEntry> slots = List.of(
                createSlot(classA.getId(), subDsa.getId(), demoTeacher.getId(), ay.getId(), "MONDAY", "09:00", "10:00", "Room 301", now),
                createSlot(classA.getId(), subDbms.getId(), demoTeacher.getId(), ay.getId(), "TUESDAY", "10:15", "11:15", "Lab 2", now),
                createSlot(classA.getId(), subSe.getId(), demoTeacher.getId(), ay.getId(), "WEDNESDAY", "09:00", "10:00", "Room 301", now),
                createSlot(classA.getId(), subDsa.getId(), demoTeacher.getId(), ay.getId(), "THURSDAY", "11:30", "12:30", "Room 304", now),
                createSlot(classA.getId(), subDbms.getId(), demoTeacher.getId(), ay.getId(), "FRIDAY", "09:00", "10:00", "Lab 2", now),
                createSlot(classB.getId(), subDsa.getId(), demoTeacher.getId(), ay.getId(), "MONDAY", "10:15", "11:15", "Room 302", now),
                createSlot(classB.getId(), subDbms.getId(), demoTeacher.getId(), ay.getId(), "WEDNESDAY", "10:15", "11:15", "Lab 1", now),
                createSlot(classB.getId(), subSe.getId(), demoTeacher.getId(), ay.getId(), "FRIDAY", "10:15", "11:15", "Room 302", now)
        );
        slots.forEach(timetableRepository::insert);

        FeeStructure sem3Fee = new FeeStructure();
        sem3Fee.setId(new ObjectId());
        sem3Fee.setName("B.Sc. CS Semester 3 Tuition & Lab Fee");
        sem3Fee.setCourseId(bscCs.getId());
        sem3Fee.setAcademicYearId(ay.getId());
        sem3Fee.setSemester(3);
        sem3Fee.setTuitionFee(2200.0);
        sem3Fee.setLibraryFee(150.0);
        sem3Fee.setLabFee(300.0);
        sem3Fee.setExamFee(100.0);
        sem3Fee.setOtherFee(50.0);
        sem3Fee.recalculateTotal();
        sem3Fee.setDueDate(LocalDate.now().plusDays(20));
        sem3Fee.setDemo(true);
        sem3Fee.setCreatedAt(now);
        feeStructureRepository.insert(sem3Fee);

        paymentRepository.insert(createPayment("RCPT-2026-1001", stuList.get(0).getId(), sem3Fee.getId(), 2000.0, "CARD", "PARTIAL", "TXN-DEMO-8841", demoAdmin.getId(), now.minusSeconds(86400L * 10)));
        paymentRepository.insert(createPayment("RCPT-2026-1002", stuList.get(1).getId(), sem3Fee.getId(), 2800.0, "BANK_TRANSFER", "PAID", "TXN-DEMO-8842", demoAdmin.getId(), now.minusSeconds(86400L * 8)));
        paymentRepository.insert(createPayment("RCPT-2026-1003", stuList.get(2).getId(), sem3Fee.getId(), 1400.0, "ONLINE", "PARTIAL", "TXN-DEMO-8843", demoAdmin.getId(), now.minusSeconds(86400L * 5)));

        Announcement a1 = new Announcement();
        a1.setId(new ObjectId());
        a1.setTitle("Semester 3 Lab Project Submissions");
        a1.setContent("Please upload your MongoDB & JavaFX project architecture proposals by Friday 5:00 PM.");
        a1.setTargetRole("STUDENT");
        a1.setTargetClassId(classA.getId());
        a1.setTargetDepartmentId(csDept.getId());
        a1.setAuthorUserId(demoTeacherUser.getId());
        a1.setAuthorName("Dr. Elena Carter");
        a1.setPriority("IMPORTANT");
        a1.setPinned(true);
        a1.setDemo(true);
        a1.setCreatedAt(now.minusSeconds(86400L * 2));
        announcementRepository.insert(a1);

        Announcement a2 = new Announcement();
        a2.setId(new ObjectId());
        a2.setTitle("Midterm Grade Review Window Open");
        a2.setContent("Students can review their midterm scripts during office hours (Mon-Wed, 2:00 PM - 4:00 PM).");
        a2.setTargetRole("ALL");
        a2.setAuthorUserId(demoAdmin.getId());
        a2.setAuthorName("Morgan Vance (Demo Admin)");
        a2.setPriority("NORMAL");
        a2.setPinned(false);
        a2.setDemo(true);
        a2.setCreatedAt(now.minusSeconds(3600L * 12));
        announcementRepository.insert(a2);

        learnVideoRepository.insert(createVideo("Trees, Graphs & Shortest Paths (Dijkstra)",
                "Visual walkthrough of BFS, DFS, and priority-queue Dijkstra implementation in Java.",
                subDsa.getId(), classA.getId(), demoTeacher.getId(), "Dr. Elena Carter",
                "https://www.youtube.com/watch?v=GazC3A4OQTE", 28, now.minusSeconds(86400L * 4)));
        learnVideoRepository.insert(createVideo("MongoDB Aggregation & Indexing Deep Dive",
                "Designing compound indexes, $jsonSchema validation, and POJO codecs.",
                subDbms.getId(), classA.getId(), demoTeacher.getId(), "Dr. Elena Carter",
                "https://www.youtube.com/watch?v=-56x56UppqQ", 35, now.minusSeconds(86400L * 2)));
        learnVideoRepository.insert(createVideo("Layered MVC + Service Architecture in JavaFX",
                "Structuring controllers, services, repositories, and clean separation of concerns.",
                subSe.getId(), classB.getId(), demoTeacher.getId(), "Dr. Elena Carter",
                "https://www.youtube.com/watch?v=1ab7R1A3xP0", 24, now.minusSeconds(86400L)));

        AuditLog seedLog = new AuditLog();
        seedLog.setId(new ObjectId());
        seedLog.setUsername("SYSTEM");
        seedLog.setRole("SYSTEM");
        seedLog.setAction("[DEMO] SEED_OFFLINE_DEMO_DATA");
        seedLog.setModule("SYSTEM");
        seedLog.setDetails("Initialized offline demo dataset with 2 classes and 16 students.");
        seedLog.setDemo(true);
        seedLog.setTimestamp(now);
        auditLogRepository.insert(seedLog);
    }

    private Department createDept(String code, String name, String desc, Instant now) {
        Department d = new Department();
        d.setId(new ObjectId());
        d.setCode(code);
        d.setName(name);
        d.setDescription(desc);
        d.setActive(true);
        d.setCreatedAt(now);
        return d;
    }

    private Course createCourse(String code, String name, ObjectId deptId, int semesters, int credits, Instant now) {
        Course c = new Course();
        c.setId(new ObjectId());
        c.setCode(code);
        c.setName(name);
        c.setDepartmentId(deptId);
        c.setDurationSemesters(semesters);
        c.setTotalCredits(credits);
        c.setDescription(name + " undergraduate program");
        c.setActive(true);
        c.setCreatedAt(now);
        return c;
    }

    private Subject createSubject(String code, String name, ObjectId courseId, ObjectId deptId, int semester, int credits, Instant now) {
        Subject s = new Subject();
        s.setId(new ObjectId());
        s.setCode(code);
        s.setName(name);
        s.setCourseId(courseId);
        s.setDepartmentId(deptId);
        s.setSemester(semester);
        s.setCredits(credits);
        s.setActive(true);
        s.setCreatedAt(now);
        return s;
    }

    private User createUser(String username, String password, String email, String fullName, Role role, Instant now) {
        User u = new User();
        u.setId(new ObjectId());
        u.setUsername(username);
        u.setPasswordHash(PasswordUtil.hash(password));
        u.setEmail(email);
        u.setFullName(fullName);
        u.setRole(role);
        u.setActive(true);
        u.setLocked(false);
        u.setFailedLoginAttempts(0);
        u.setMustChangePassword(false);
        u.setDemo(true);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        return u;
    }

    private ClassSection createClass(String name, ObjectId courseId, ObjectId deptId, ObjectId ayId,
                                     int semester, String section, ObjectId teacherId, int capacity, Instant now) {
        ClassSection cs = new ClassSection();
        cs.setId(new ObjectId());
        cs.setName(name);
        cs.setCourseId(courseId);
        cs.setDepartmentId(deptId);
        cs.setAcademicYearId(ayId);
        cs.setSemester(semester);
        cs.setSection(section);
        cs.setClassTeacherId(teacherId);
        cs.setCapacity(capacity);
        cs.setDemo(true);
        cs.setActive(true);
        cs.setCreatedAt(now);
        return cs;
    }

    private Exam createExam(String name, String type, ObjectId courseId, ObjectId classId, ObjectId ayId,
                            int semester, LocalDate date, double maxMarks, double passingMarks, Instant now) {
        Exam exam = new Exam();
        exam.setId(new ObjectId());
        exam.setName(name);
        exam.setExamType(type);
        exam.setCourseId(courseId);
        exam.setClassId(classId);
        exam.setAcademicYearId(ayId);
        exam.setSemester(semester);
        exam.setExamDate(date);
        exam.setMaxMarks(maxMarks);
        exam.setPassingMarks(passingMarks);
        exam.setDemo(true);
        exam.setCreatedAt(now);
        return exam;
    }

    private Mark buildMark(ObjectId studentId, ObjectId examId, ObjectId subjectId, ObjectId classId,
                           double obtained, double max, ObjectId enteredBy, Instant now) {
        double pct = (obtained / max) * 100.0;
        String grade;
        double gp;
        if (pct >= 90) { grade = "A+"; gp = 4.0; }
        else if (pct >= 80) { grade = "A"; gp = 3.7; }
        else if (pct >= 70) { grade = "B+"; gp = 3.3; }
        else if (pct >= 60) { grade = "B"; gp = 3.0; }
        else if (pct >= 50) { grade = "C"; gp = 2.0; }
        else if (pct >= 40) { grade = "D"; gp = 1.0; }
        else { grade = "F"; gp = 0.0; }

        Mark mark = new Mark();
        mark.setId(new ObjectId());
        mark.setStudentId(studentId);
        mark.setExamId(examId);
        mark.setSubjectId(subjectId);
        mark.setClassId(classId);
        mark.setMarksObtained(obtained);
        mark.setMaxMarks(max);
        mark.setPercentage(Math.round(pct * 100.0) / 100.0);
        mark.setGrade(grade);
        mark.setGradePoint(gp);
        mark.setEnteredByUserId(enteredBy);
        mark.setRemarks(pct >= 85 ? "Excellent performance" : "Satisfactory");
        mark.setDemo(true);
        mark.setCreatedAt(now);
        mark.setUpdatedAt(now);
        return mark;
    }

    private TimetableEntry createSlot(ObjectId classId, ObjectId subjectId, ObjectId teacherId, ObjectId ayId,
                                      String day, String start, String end, String room, Instant now) {
        TimetableEntry entry = new TimetableEntry();
        entry.setId(new ObjectId());
        entry.setClassId(classId);
        entry.setSubjectId(subjectId);
        entry.setTeacherId(teacherId);
        entry.setAcademicYearId(ayId);
        entry.setDayOfWeek(day);
        entry.setStartTime(start);
        entry.setEndTime(end);
        entry.setRoom(room);
        entry.setDemo(true);
        entry.setCreatedAt(now);
        return entry;
    }

    private Payment createPayment(String receipt, ObjectId studentId, ObjectId feeId, double amount,
                                  String method, String status, String txnRef, ObjectId collectedBy, Instant paidAt) {
        Payment p = new Payment();
        p.setId(new ObjectId());
        p.setReceiptNumber(receipt);
        p.setStudentId(studentId);
        p.setFeeId(feeId);
        p.setAmountPaid(amount);
        p.setPaymentMethod(method);
        p.setStatus(status);
        p.setTransactionRef(txnRef);
        p.setCollectedByUserId(collectedBy);
        p.setPaidAt(paidAt);
        p.setRemarks("Seeded demo payment");
        p.setDemo(true);
        return p;
    }

    private LearnVideo createVideo(String title, String description, ObjectId subjectId, ObjectId classId,
                                   ObjectId teacherId, String teacherName, String url, int durationMins, Instant now) {
        LearnVideo v = new LearnVideo();
        v.setId(new ObjectId());
        v.setTitle(title);
        v.setDescription(description);
        v.setSubjectId(subjectId);
        v.setClassId(classId);
        v.setTeacherId(teacherId);
        v.setTeacherName(teacherName);
        v.setVideoUrl(url);
        v.setDurationMinutes(durationMins);
        v.setDemo(true);
        v.setCreatedAt(now);
        return v;
    }
}
