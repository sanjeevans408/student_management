package com.edusphere.sms.controller;

import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.NavigationManager;
import com.edusphere.sms.util.ThemeManager;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.List;

/**
 * Shell layout controller hosting the role-filtered sidebar navigation,
 * top bar user badge, DEMO MODE banner with 30-minute auto-expiry timer,
 * light/dark theme toggle, and content area.
 */
public class MainLayoutController {

    @FXML private StackPane contentArea;
    @FXML private HBox demoBanner;
    @FXML private Label demoCountdownLabel;
    @FXML private Label userBadgeLabel;
    @FXML private Button themeToggleButton;

    @FXML private Button navDashboardBtn;
    @FXML private Button navStudentsBtn;
    @FXML private Button navTeachersBtn;
    @FXML private Button navAcademicsBtn;
    @FXML private Button navAttendanceBtn;
    @FXML private Button navExamsBtn;
    @FXML private Button navTimetableBtn;
    @FXML private Button navFeesBtn;
    @FXML private Button navLearnVideosBtn;
    @FXML private Button navAnnouncementsBtn;
    @FXML private Button navReportsBtn;
    @FXML private Button navUsersBtn;
    @FXML private Button navAuditLogsBtn;
    @FXML private Button navSettingsBtn;
    @FXML private Button navProfileBtn;

    private List<Button> navButtons;
    private Timeline demoExpiryTimer;

    @FXML
    public void initialize() {
        NavigationManager.getInstance().setContentArea(contentArea);

        navButtons = List.of(
                navDashboardBtn, navStudentsBtn, navTeachersBtn, navAcademicsBtn,
                navAttendanceBtn, navExamsBtn, navTimetableBtn, navFeesBtn,
                navLearnVideosBtn, navAnnouncementsBtn, navReportsBtn, navUsersBtn,
                navAuditLogsBtn, navSettingsBtn, navProfileBtn
        );

        User current = SessionManager.getInstance().getCurrentUser();
        if (current == null) {
            NavigationManager.getInstance().showLogin();
            return;
        }

        userBadgeLabel.setText(current.getFullName() + " • " + current.getRole().name());
        configureRoleVisibility(current.getRole());
        configureDemoBanner();
        updateThemeLabel();

        selectNav(navDashboardBtn, "/fxml/dashboard.fxml");
    }

    private void configureRoleVisibility(Role role) {
        boolean isAdmin = role == Role.ADMIN;
        boolean isTeacher = role == Role.TEACHER;
        boolean isStudent = role == Role.STUDENT;

        setVisible(navStudentsBtn, isAdmin || isTeacher);
        setVisible(navTeachersBtn, isAdmin);
        setVisible(navAcademicsBtn, isAdmin || isTeacher);
        setVisible(navFeesBtn, isAdmin || isStudent);
        setVisible(navReportsBtn, isAdmin || isTeacher);
        setVisible(navUsersBtn, isAdmin);
        setVisible(navAuditLogsBtn, isAdmin);
        setVisible(navSettingsBtn, isAdmin);
    }

    private void configureDemoBanner() {
        boolean isDemo = SessionManager.getInstance().isDemoSession();
        demoBanner.setVisible(isDemo);
        demoBanner.setManaged(isDemo);
        if (isDemo) {
            updateDemoCountdown();
            demoExpiryTimer = new Timeline(new KeyFrame(Duration.seconds(30), e -> checkDemoExpiration()));
            demoExpiryTimer.setCycleCount(Timeline.INDEFINITE);
            demoExpiryTimer.play();
        }
    }

    private void checkDemoExpiration() {
        if (SessionManager.getInstance().isDemoSessionExpired()) {
            stopTimer();
            ServiceRegistry.getInstance().getAuthService().logout();
            AlertUtil.showWarning("Demo Session Expired",
                    "Your 30-minute demo session has expired. Returning to the login screen.");
            NavigationManager.getInstance().showLogin();
        } else {
            updateDemoCountdown();
        }
    }

    private void updateDemoCountdown() {
        long mins = SessionManager.getInstance().getRemainingDemoMinutes();
        String modeLabel = ServiceRegistry.getInstance().isOfflineDemoMode()
                ? "DEMO MODE (Offline Sandbox)"
                : "DEMO MODE";
        demoCountdownLabel.setText(modeLabel + "  •  Expires in " + mins + " min");
    }

    private void stopTimer() {
        if (demoExpiryTimer != null) {
            demoExpiryTimer.stop();
        }
    }

    @FXML private void goDashboard() { selectNav(navDashboardBtn, "/fxml/dashboard.fxml"); }
    @FXML private void goStudents() { selectNav(navStudentsBtn, "/fxml/students.fxml"); }
    @FXML private void goTeachers() { selectNav(navTeachersBtn, "/fxml/teachers.fxml"); }
    @FXML private void goAcademics() { selectNav(navAcademicsBtn, "/fxml/academics.fxml"); }
    @FXML private void goAttendance() { selectNav(navAttendanceBtn, "/fxml/attendance.fxml"); }
    @FXML private void goExams() { selectNav(navExamsBtn, "/fxml/exams-marks.fxml"); }
    @FXML private void goTimetable() { selectNav(navTimetableBtn, "/fxml/timetable.fxml"); }
    @FXML private void goFees() { selectNav(navFeesBtn, "/fxml/fees.fxml"); }
    @FXML private void goLearnVideos() { selectNav(navLearnVideosBtn, "/fxml/learn-videos.fxml"); }
    @FXML private void goAnnouncements() { selectNav(navAnnouncementsBtn, "/fxml/announcements.fxml"); }
    @FXML private void goReports() { selectNav(navReportsBtn, "/fxml/reports.fxml"); }
    @FXML private void goUsers() { selectNav(navUsersBtn, "/fxml/users.fxml"); }
    @FXML private void goAuditLogs() { selectNav(navAuditLogsBtn, "/fxml/audit-logs.fxml"); }
    @FXML private void goSettings() { selectNav(navSettingsBtn, "/fxml/settings.fxml"); }
    @FXML private void goProfile() { selectNav(navProfileBtn, "/fxml/profile.fxml"); }

    @FXML
    private void handleToggleTheme() {
        if (contentArea.getScene() != null) {
            ThemeManager.getInstance().toggle(contentArea.getScene());
            updateThemeLabel();
        }
    }

    @FXML
    private void handleLogout() {
        stopTimer();
        if (ServiceRegistry.getInstance().isInitialized()) {
            ServiceRegistry.getInstance().getAuthService().logout();
        } else {
            SessionManager.getInstance().clear();
        }
        NavigationManager.getInstance().showLogin();
    }

    private void selectNav(Button activeBtn, String fxml) {
        for (Button b : navButtons) {
            b.getStyleClass().remove("nav-button-active");
        }
        if (activeBtn != null && !activeBtn.getStyleClass().contains("nav-button-active")) {
            activeBtn.getStyleClass().add("nav-button-active");
        }
        NavigationManager.getInstance().navigateContent(fxml);
    }

    private void setVisible(Button btn, boolean visible) {
        btn.setVisible(visible);
        btn.setManaged(visible);
    }

    private void updateThemeLabel() {
        themeToggleButton.setText(ThemeManager.getInstance().isDarkMode() ? "Light Mode" : "Dark Mode");
    }
}
