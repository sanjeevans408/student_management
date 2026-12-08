package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.service.DashboardService;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.NavigationManager;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;

import java.util.List;

/**
 * Role-specific Dashboard controller rendering tailored KPIs, quick actions,
 * charts, and (for Students) profile and mark detail previews.
 */
public class DashboardController {

    @FXML private Label welcomeLabel;
    @FXML private Label roleSubtitleLabel;

    @FXML private Label kpi1Title; @FXML private Label kpi1Value;
    @FXML private Label kpi2Title; @FXML private Label kpi2Value;
    @FXML private Label kpi3Title; @FXML private Label kpi3Value;
    @FXML private Label kpi4Title; @FXML private Label kpi4Value;
    @FXML private Label kpi5Title; @FXML private Label kpi5Value;

    @FXML private Button quickAction1Btn;
    @FXML private Button quickAction2Btn;
    @FXML private Button quickAction3Btn;
    @FXML private Button quickAction4Btn;
    @FXML private Button quickAction5Btn;

    @FXML private HBox studentPanelsBox;
    @FXML private Label stuRollLabel;
    @FXML private Label stuClassLabel;
    @FXML private Label stuEmailLabel;
    @FXML private Label stuPhoneLabel;
    @FXML private Label stuAddressLabel;
    @FXML private Label stuGuardianLabel;
    @FXML private TableView<DashboardService.MarkPreview> stuMarksTable;
    @FXML private TableColumn<DashboardService.MarkPreview, String> stuMarkSubCol;
    @FXML private TableColumn<DashboardService.MarkPreview, String> stuMarkScoreCol;
    @FXML private TableColumn<DashboardService.MarkPreview, Number> stuMarkPctCol;
    @FXML private TableColumn<DashboardService.MarkPreview, String> stuMarkGradeCol;
    @FXML private TableColumn<DashboardService.MarkPreview, Number> stuMarkGpaCol;

    @FXML private LineChart<String, Number> attendanceTrendChart;
    @FXML private PieChart gradeDistributionChart;
    @FXML private Label barChartTitleLabel;
    @FXML private BarChart<String, Number> enrollmentBarChart;

    private Role activeRole = Role.ADMIN;

    @FXML
    public void initialize() {
        User current = SessionManager.getInstance().getCurrentUser();
        if (current != null) {
            activeRole = current.getRole();
            welcomeLabel.setText("Welcome back, " + current.getFullName());
            roleSubtitleLabel.setText(switch (activeRole) {
                case ADMIN -> "Administrator Overview • Institution-wide metrics & controls";
                case TEACHER -> "Faculty Workspace • Assigned classes, students, marks & learning videos";
                case STUDENT -> "Student Portal • Attendance, mark details, learning videos & profile";
            });
            configureQuickActionLabels();
        }

        stuMarkSubCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().subject()));
        stuMarkScoreCol.setCellValueFactory(c -> new SimpleStringProperty(
                String.format("%.1f / %.1f", c.getValue().obtained(), c.getValue().max())));
        stuMarkPctCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().percentage()));
        stuMarkGradeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().grade()));
        stuMarkGpaCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().gradePoint()));

        loadMetrics();
    }

    private void configureQuickActionLabels() {
        switch (activeRole) {
            case ADMIN -> {
                quickAction1Btn.setText("Manage Students");
                quickAction2Btn.setText("Manage Teachers");
                quickAction3Btn.setText("Fees & Receipts");
                quickAction4Btn.setText("Reports & Export");
                quickAction5Btn.setText("Users & Settings");
            }
            case TEACHER -> {
                quickAction1Btn.setText("Mark Attendance");
                quickAction2Btn.setText("Store Student Marks");
                quickAction3Btn.setText("Manage My Students");
                quickAction4Btn.setText("Learn Videos");
                quickAction5Btn.setText("Class Announcements");
            }
            case STUDENT -> {
                quickAction1Btn.setText("My Mark Details");
                quickAction2Btn.setText("Watch Learn Videos");
                quickAction3Btn.setText("My Profile");
                quickAction4Btn.setText("My Attendance");
                quickAction5Btn.setText("Fee Status");
            }
        }
    }

    private void loadMetrics() {
        try {
            DashboardService.DashboardSummary s = ServiceRegistry.getInstance().getDashboardService().getSummary();

            List<DashboardService.KpiCard> kpis = s.kpis();
            if (kpis.size() >= 5) {
                kpi1Title.setText(kpis.get(0).label()); kpi1Value.setText(kpis.get(0).value());
                kpi2Title.setText(kpis.get(1).label()); kpi2Value.setText(kpis.get(1).value());
                kpi3Title.setText(kpis.get(2).label()); kpi3Value.setText(kpis.get(2).value());
                kpi4Title.setText(kpis.get(3).label()); kpi4Value.setText(kpis.get(3).value());
                kpi5Title.setText(kpis.get(4).label()); kpi5Value.setText(kpis.get(4).value());
            }

            boolean isStudent = s.role() == Role.STUDENT;
            studentPanelsBox.setVisible(isStudent);
            studentPanelsBox.setManaged(isStudent);
            if (isStudent) {
                var p = s.studentProfile();
                if (p != null) {
                    stuRollLabel.setText("Roll No: " + p.rollNumber());
                    stuClassLabel.setText("Class: " + p.className());
                    stuEmailLabel.setText("Email: " + p.email());
                    stuPhoneLabel.setText("Phone: " + p.phone());
                    stuAddressLabel.setText("Address: " + p.address());
                    stuGuardianLabel.setText("Guardian: " + p.guardian());
                }
                stuMarksTable.setItems(FXCollections.observableArrayList(s.studentMarks()));
            }

            // Attendance trend line chart
            XYChart.Series<String, Number> trendSeries = new XYChart.Series<>();
            trendSeries.setName("Attendance %");
            s.attendanceTrendByDate().forEach((date, pct) ->
                    trendSeries.getData().add(new XYChart.Data<>(date, pct)));
            attendanceTrendChart.getData().clear();
            attendanceTrendChart.getData().add(trendSeries);

            // Grade distribution pie chart
            var pieData = FXCollections.<PieChart.Data>observableArrayList();
            s.gradeDistribution().forEach((grade, count) ->
                    pieData.add(new PieChart.Data(grade + " (" + count + ")", count)));
            gradeDistributionChart.setData(pieData);

            // Dynamic bar chart
            barChartTitleLabel.setText(s.barChartTitle());
            XYChart.Series<String, Number> barSeries = new XYChart.Series<>();
            s.barChartData().forEach((label, val) ->
                    barSeries.getData().add(new XYChart.Data<>(label, val)));
            enrollmentBarChart.getData().clear();
            enrollmentBarChart.getData().add(barSeries);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Dashboard Error", ex.getMessage());
        }
    }

    @FXML
    private void handleQuickAction1() {
        switch (activeRole) {
            case ADMIN -> NavigationManager.getInstance().navigateContent("/fxml/students.fxml");
            case TEACHER -> NavigationManager.getInstance().navigateContent("/fxml/attendance.fxml");
            case STUDENT -> NavigationManager.getInstance().navigateContent("/fxml/exams-marks.fxml");
        }
    }

    @FXML
    private void handleQuickAction2() {
        switch (activeRole) {
            case ADMIN -> NavigationManager.getInstance().navigateContent("/fxml/teachers.fxml");
            case TEACHER -> NavigationManager.getInstance().navigateContent("/fxml/exams-marks.fxml");
            case STUDENT -> NavigationManager.getInstance().navigateContent("/fxml/learn-videos.fxml");
        }
    }

    @FXML
    private void handleQuickAction3() {
        switch (activeRole) {
            case ADMIN -> NavigationManager.getInstance().navigateContent("/fxml/fees.fxml");
            case TEACHER -> NavigationManager.getInstance().navigateContent("/fxml/students.fxml");
            case STUDENT -> NavigationManager.getInstance().navigateContent("/fxml/profile.fxml");
        }
    }

    @FXML
    private void handleQuickAction4() {
        switch (activeRole) {
            case ADMIN -> NavigationManager.getInstance().navigateContent("/fxml/reports.fxml");
            case TEACHER -> NavigationManager.getInstance().navigateContent("/fxml/learn-videos.fxml");
            case STUDENT -> NavigationManager.getInstance().navigateContent("/fxml/attendance.fxml");
        }
    }

    @FXML
    private void handleQuickAction5() {
        switch (activeRole) {
            case ADMIN -> NavigationManager.getInstance().navigateContent("/fxml/users.fxml");
            case TEACHER -> NavigationManager.getInstance().navigateContent("/fxml/announcements.fxml");
            case STUDENT -> NavigationManager.getInstance().navigateContent("/fxml/fees.fxml");
        }
    }

    @FXML
    private void handleOpenProfile() {
        NavigationManager.getInstance().navigateContent("/fxml/profile.fxml");
    }

    @FXML
    private void handleOpenMarks() {
        NavigationManager.getInstance().navigateContent("/fxml/exams-marks.fxml");
    }
}
