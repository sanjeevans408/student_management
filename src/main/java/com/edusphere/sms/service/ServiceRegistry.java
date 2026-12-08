package com.edusphere.sms.service;

import com.edusphere.sms.config.AppConfig;
import com.edusphere.sms.config.MongoConfig;
import com.edusphere.sms.repository.AcademicYearRepository;
import com.edusphere.sms.repository.AnnouncementRepository;
import com.edusphere.sms.repository.AttendanceRepository;
import com.edusphere.sms.repository.AuditLogRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.CourseRepository;
import com.edusphere.sms.repository.DataSeeder;
import com.edusphere.sms.repository.DemoSessionRepository;
import com.edusphere.sms.repository.DepartmentRepository;
import com.edusphere.sms.repository.EnrollmentRepository;
import com.edusphere.sms.repository.ExamRepository;
import com.edusphere.sms.repository.FeeStructureRepository;
import com.edusphere.sms.repository.InMemoryDemoStore;
import com.edusphere.sms.repository.LearnVideoRepository;
import com.edusphere.sms.repository.MarkRepository;
import com.edusphere.sms.repository.MongoSchemaManager;
import com.edusphere.sms.repository.PaymentRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.SubjectRepository;
import com.edusphere.sms.repository.SystemSettingRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.repository.TimetableRepository;
import com.edusphere.sms.repository.UserRepository;
import com.mongodb.client.MongoDatabase;

/**
 * Central dependency container wiring MongoDB repositories and domain services.
 */
public final class ServiceRegistry {

    private static final ServiceRegistry INSTANCE = new ServiceRegistry();

    private boolean atlasConnected = false;
    private boolean offlineDemoMode = false;

    private UserRepository userRepository;
    private DemoSessionRepository demoSessionRepository;
    private AuditLogRepository auditLogRepository;
    private SystemSettingRepository systemSettingRepository;
    private DepartmentRepository departmentRepository;
    private CourseRepository courseRepository;
    private SubjectRepository subjectRepository;
    private AcademicYearRepository academicYearRepository;
    private ClassSectionRepository classSectionRepository;
    private EnrollmentRepository enrollmentRepository;
    private TeacherRepository teacherRepository;
    private StudentRepository studentRepository;
    private AttendanceRepository attendanceRepository;
    private ExamRepository examRepository;
    private MarkRepository markRepository;
    private TimetableRepository timetableRepository;
    private FeeStructureRepository feeStructureRepository;
    private PaymentRepository paymentRepository;
    private AnnouncementRepository announcementRepository;
    private LearnVideoRepository learnVideoRepository;

    private DataSeeder dataSeeder;
    private AuditLogService auditLogService;
    private SettingsService settingsService;
    private AuthService authService;
    private UserService userService;
    private AcademicService academicService;
    private TeacherService teacherService;
    private StudentService studentService;
    private AttendanceService attendanceService;
    private ExamMarkService examMarkService;
    private TimetableService timetableService;
    private FeeService feeService;
    private AnnouncementService announcementService;
    private LearnVideoService learnVideoService;
    private ReportExportService reportExportService;
    private DashboardService dashboardService;

    private ServiceRegistry() {
    }

    public static ServiceRegistry getInstance() {
        return INSTANCE;
    }

    /**
     * Connects to MongoDB Atlas, verifies schema/indexes, seeds initial data, and wires services.
     */
    public synchronized void initialize() {
        MongoConfig mongoConfig = MongoConfig.getInstance();
        mongoConfig.connect();
        MongoDatabase db = mongoConfig.getDatabase();

        if (!atlasConnected) {
            new MongoSchemaManager(db).initializeSchema();
            this.dataSeeder = new DataSeeder(db);
            this.dataSeeder.seedIfEmpty();

            this.userRepository = new UserRepository(db);
            this.demoSessionRepository = new DemoSessionRepository(db);
            this.auditLogRepository = new AuditLogRepository(db);
            this.systemSettingRepository = new SystemSettingRepository(db);
            this.departmentRepository = new DepartmentRepository(db);
            this.courseRepository = new CourseRepository(db);
            this.subjectRepository = new SubjectRepository(db);
            this.academicYearRepository = new AcademicYearRepository(db);
            this.classSectionRepository = new ClassSectionRepository(db);
            this.enrollmentRepository = new EnrollmentRepository(db);
            this.teacherRepository = new TeacherRepository(db);
            this.studentRepository = new StudentRepository(db);
            this.attendanceRepository = new AttendanceRepository(db);
            this.examRepository = new ExamRepository(db);
            this.markRepository = new MarkRepository(db);
            this.timetableRepository = new TimetableRepository(db);
            this.feeStructureRepository = new FeeStructureRepository(db);
            this.paymentRepository = new PaymentRepository(db);
            this.announcementRepository = new AnnouncementRepository(db);
            this.learnVideoRepository = new LearnVideoRepository(db);

            wireServices();
            this.atlasConnected = true;
            this.offlineDemoMode = false;
        }
    }

    /**
     * Initializes an in-memory demo sandbox when MongoDB Atlas is not configured or unreachable
     * and {@code demo.enabled=true}.
     */
    public synchronized void initializeOfflineDemo() {
        if (!AppConfig.getInstance().isDemoEnabled()) {
            throw new IllegalStateException("Demo mode is disabled in configuration.");
        }
        if (atlasConnected || offlineDemoMode) {
            return;
        }

        InMemoryDemoStore store = new InMemoryDemoStore();
        this.dataSeeder = null;
        this.userRepository = store.userRepository;
        this.demoSessionRepository = store.demoSessionRepository;
        this.auditLogRepository = store.auditLogRepository;
        this.systemSettingRepository = store.systemSettingRepository;
        this.departmentRepository = store.departmentRepository;
        this.courseRepository = store.courseRepository;
        this.subjectRepository = store.subjectRepository;
        this.academicYearRepository = store.academicYearRepository;
        this.classSectionRepository = store.classSectionRepository;
        this.enrollmentRepository = store.enrollmentRepository;
        this.teacherRepository = store.teacherRepository;
        this.studentRepository = store.studentRepository;
        this.attendanceRepository = store.attendanceRepository;
        this.examRepository = store.examRepository;
        this.markRepository = store.markRepository;
        this.timetableRepository = store.timetableRepository;
        this.feeStructureRepository = store.feeStructureRepository;
        this.paymentRepository = store.paymentRepository;
        this.announcementRepository = store.announcementRepository;
        this.learnVideoRepository = store.learnVideoRepository;

        wireServices();
        this.offlineDemoMode = true;
    }

    private void wireServices() {
        this.auditLogService = new AuditLogService(auditLogRepository);
        this.settingsService = new SettingsService(systemSettingRepository, auditLogService);
        this.authService = new AuthService(userRepository, demoSessionRepository, settingsService, auditLogService);
        this.userService = new UserService(userRepository, auditLogService, dataSeeder);
        this.academicService = new AcademicService(
                departmentRepository, courseRepository, subjectRepository,
                academicYearRepository, classSectionRepository, teacherRepository, auditLogService);
        this.teacherService = new TeacherService(teacherRepository, userRepository, auditLogService);
        this.studentService = new StudentService(
                studentRepository, userRepository, classSectionRepository,
                courseRepository, academicYearRepository, enrollmentRepository, teacherRepository, auditLogService);
        this.attendanceService = new AttendanceService(
                attendanceRepository, studentRepository, classSectionRepository,
                teacherRepository, settingsService, auditLogService);
        this.examMarkService = new ExamMarkService(
                examRepository, markRepository, studentRepository, subjectRepository,
                classSectionRepository, teacherRepository, settingsService, auditLogService);
        this.timetableService = new TimetableService(
                timetableRepository, classSectionRepository, teacherRepository, studentRepository, auditLogService);
        this.feeService = new FeeService(feeStructureRepository, paymentRepository, studentRepository, auditLogService);
        this.announcementService = new AnnouncementService(
                announcementRepository, studentRepository, teacherRepository, classSectionRepository, auditLogService);
        this.learnVideoService = new LearnVideoService(
                learnVideoRepository, teacherRepository, studentRepository, classSectionRepository, auditLogService);
        this.reportExportService = new ReportExportService(
                studentService, attendanceService, attendanceRepository,
                examMarkService, feeService, classSectionRepository, auditLogService);
        this.dashboardService = new DashboardService(
                studentRepository, teacherRepository, departmentRepository,
                classSectionRepository, subjectRepository, attendanceRepository,
                markRepository, learnVideoRepository, feeService, settingsService);
    }

    public boolean isInitialized() {
        return atlasConnected || offlineDemoMode;
    }

    public boolean isAtlasConnected() {
        return atlasConnected;
    }

    public boolean isOfflineDemoMode() {
        return offlineDemoMode;
    }

    public AuditLogService getAuditLogService() {
        return auditLogService;
    }

    public SettingsService getSettingsService() {
        return settingsService;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public UserService getUserService() {
        return userService;
    }

    public DataSeeder getDataSeeder() {
        return dataSeeder;
    }

    public AcademicService getAcademicService() {
        return academicService;
    }

    public TeacherService getTeacherService() {
        return teacherService;
    }

    public StudentService getStudentService() {
        return studentService;
    }

    public AttendanceService getAttendanceService() {
        return attendanceService;
    }

    public ExamMarkService getExamMarkService() {
        return examMarkService;
    }

    public TimetableService getTimetableService() {
        return timetableService;
    }

    public FeeService getFeeService() {
        return feeService;
    }

    public AnnouncementService getAnnouncementService() {
        return announcementService;
    }

    public LearnVideoService getLearnVideoService() {
        return learnVideoService;
    }

    public ReportExportService getReportExportService() {
        return reportExportService;
    }

    public DashboardService getDashboardService() {
        return dashboardService;
    }
}
