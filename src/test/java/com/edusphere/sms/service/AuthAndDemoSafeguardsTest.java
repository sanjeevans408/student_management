package com.edusphere.sms.service;

import com.edusphere.sms.config.AppConfig;
import com.edusphere.sms.model.DemoSession;
import com.edusphere.sms.model.GradingRule;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.SystemSetting;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.DataSeeder;
import com.edusphere.sms.repository.DemoSessionRepository;
import com.edusphere.sms.repository.SystemSettingRepository;
import com.edusphere.sms.repository.UserRepository;
import com.edusphere.sms.service.exception.AuthenticationException;
import com.edusphere.sms.service.exception.DemoRestrictionException;
import com.edusphere.sms.util.PasswordUtil;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthAndDemoSafeguardsTest {

    @Mock private UserRepository userRepository;
    @Mock private DemoSessionRepository demoSessionRepository;
    @Mock private SystemSettingRepository systemSettingRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private DataSeeder dataSeeder;

    private SettingsService settingsService;
    private AuthService authService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        SessionManager.getInstance().clear();
        SystemSetting defaults = new SystemSetting();
        defaults.setInstitutionName("Test Institute");
        defaults.setAttendanceThresholdPercent(75.0);
        defaults.setMaxLoginAttempts(5);
        defaults.setGradingScale(List.of(new GradingRule("A+", 90, 100, 4.0)));

        lenient().when(systemSettingRepository.findDefaultConfig()).thenReturn(Optional.of(defaults));
        settingsService = new SettingsService(systemSettingRepository, auditLogService);
        authService = new AuthService(userRepository, demoSessionRepository, settingsService, auditLogService, AppConfig.getInstance());
        userService = new UserService(userRepository, auditLogService, dataSeeder);
    }

    @AfterEach
    void tearDown() {
        SessionManager.getInstance().clear();
    }

    @Test
    void loginLocksAccountOnFifthFailedAttempt() {
        User realUser = buildUser("jdoe", "Correct@123", Role.STUDENT, false);
        realUser.setFailedLoginAttempts(4);
        when(userRepository.findByUsername("jdoe")).thenReturn(Optional.of(realUser));

        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> authService.login("jdoe", "WrongPass"));
        assertTrue(ex.getMessage().contains("locked"));
        verify(userRepository).recordFailedAttempt(realUser.getId(), 5, true);
    }

    @Test
    void demoLoginCreatesTtlSessionAndMarksSessionDemo() {
        User demoTeacher = buildUser("demo.teacher", "Teacher@123", Role.TEACHER, true);
        when(userRepository.findByUsername("demo.teacher")).thenReturn(Optional.of(demoTeacher));

        User loggedIn = authService.loginDemoRole(Role.TEACHER);
        assertEquals("demo.teacher", loggedIn.getUsername());
        assertTrue(SessionManager.getInstance().isDemoSession());
        assertNotNull(SessionManager.getInstance().getDemoSessionToken());
        verify(demoSessionRepository).insert(any(DemoSession.class));
    }

    @Test
    void demoAdminCannotModifySystemSettingsOrDeleteRealUsers() {
        User demoAdmin = buildUser("demo.admin", "Admin@123", Role.ADMIN, true);
        User realStudent = buildUser("real.student", "Pass@123", Role.STUDENT, false);

        SessionManager.getInstance().startSession(demoAdmin, true, "tok", java.time.Instant.now().plusSeconds(1800));
        when(userRepository.findById(realStudent.getId())).thenReturn(Optional.of(realStudent));

        SystemSetting updated = new SystemSetting();
        updated.setInstitutionName("Hacked");
        updated.setAttendanceThresholdPercent(50);
        updated.setMaxLoginAttempts(5);
        updated.setGradingScale(List.of(new GradingRule("A", 80, 100, 4.0)));

        assertThrows(DemoRestrictionException.class, () -> settingsService.updateSettings(updated));
        assertThrows(DemoRestrictionException.class, () -> userService.deleteUser(realStudent.getId()));
        assertThrows(DemoRestrictionException.class, () -> userService.resetDemoData());
    }

    @Test
    void realAdminCannotDeleteOrDeactivateDemoAccounts() {
        User realAdmin = buildUser("admin", "Admin@1234", Role.ADMIN, false);
        User demoStudent = buildUser("demo.student", "Student@123", Role.STUDENT, true);

        SessionManager.getInstance().startSession(realAdmin, false, null, null);
        when(userRepository.findById(demoStudent.getId())).thenReturn(Optional.of(demoStudent));

        assertThrows(DemoRestrictionException.class, () -> userService.deleteUser(demoStudent.getId()));
        assertThrows(DemoRestrictionException.class, () -> userService.setAccountActive(demoStudent.getId(), false));
        assertThrows(DemoRestrictionException.class, () -> userService.resetUserPassword(demoStudent.getId(), "New@1234", false));
    }

    @Test
    void offlineDemoModeAllowsOneClickLoginForAllThreeRolesWithSeededData() {
        ServiceRegistry registry = ServiceRegistry.getInstance();
        registry.initializeOfflineDemo();
        assertTrue(registry.isOfflineDemoMode());

        User admin = registry.getAuthService().loginDemoRole(Role.ADMIN);
        assertEquals("demo.admin", admin.getUsername());
        assertEquals(16, registry.getStudentService().searchStudents(null, null, null, null).size());
        var adminSummary = registry.getDashboardService().getSummary();
        assertEquals(Role.ADMIN, adminSummary.role());
        assertEquals("Total Students", adminSummary.kpis().get(0).label());
        registry.getAuthService().logout();

        User teacher = registry.getAuthService().loginDemoRole(Role.TEACHER);
        assertEquals("demo.teacher", teacher.getUsername());
        var teacherClasses = registry.getAcademicService().listClassesForCurrentUser();
        assertEquals(2, teacherClasses.size());
        var teacherStudents = registry.getStudentService().searchStudents(null, null, null, null);
        assertEquals(16, teacherStudents.size());
        var teacherSummary = registry.getDashboardService().getSummary();
        assertEquals(Role.TEACHER, teacherSummary.role());
        assertEquals("My Students", teacherSummary.kpis().get(0).label());

        // Teacher can edit a student in their assigned class & store marks for a specific student
        var targetStu = teacherStudents.get(0);
        targetStu.setPhone("+1-555-9901");
        registry.getStudentService().updateStudent(targetStu);
        var exams = registry.getExamMarkService().listExamsForCurrentUser();
        var subjects = registry.getAcademicService().listSubjects();
        var savedMark = registry.getExamMarkService().saveMark(
                exams.get(0).getId(), subjects.get(0).getId(), targetStu.getId(), 95.0, "Top score");
        assertEquals("A+", savedMark.getGrade());

        // Teacher can add a learning video for their assigned class
        var video = new com.edusphere.sms.model.LearnVideo();
        video.setTitle("Graph BFS Live Coding");
        video.setSubjectId(subjects.get(0).getId());
        video.setClassId(teacherClasses.get(0).getId());
        video.setVideoUrl("https://example.org/bfs.mp4");
        video.setDurationMinutes(18);
        registry.getLearnVideoService().saveVideo(video);
        registry.getAuthService().logout();

        User student = registry.getAuthService().loginDemoRole(Role.STUDENT);
        assertEquals("demo.student", student.getUsername());
        var summary = registry.getDashboardService().getSummary();
        assertEquals(Role.STUDENT, summary.role());
        assertEquals("My Attendance", summary.kpis().get(0).label());
        assertNotNull(summary.studentProfile());
        assertTrue(summary.studentMarks().size() >= 3);
        assertTrue(registry.getLearnVideoService().listVisibleForCurrentUser(null, null).size() >= 3);
        assertTrue(registry.getAnnouncementService().listVisibleForCurrentUser().size() >= 2);
        assertTrue(registry.getTimetableService().listForCurrentUser(null).size() >= 5);
        registry.getAuthService().logout();
    }

    private User buildUser(String username, String rawPass, Role role, boolean demo) {
        User u = new User();
        u.setId(new ObjectId());
        u.setUsername(username);
        u.setPasswordHash(PasswordUtil.hash(rawPass));
        u.setEmail(username + "@edusphere.edu");
        u.setFullName(username);
        u.setRole(role);
        u.setActive(true);
        u.setDemo(demo);
        return u;
    }
}
