package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.AttendanceStatus;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.service.AttendanceService;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.bson.types.ObjectId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for daily/subject-wise attendance marking, percentage calculation,
 * low-attendance alerts, and Student self-attendance history.
 */
public class AttendanceController {

    @FXML private HBox teacherAdminControls;
    @FXML private ComboBox<ClassSection> classCombo;
    @FXML private ComboBox<Subject> subjectCombo;
    @FXML private DatePicker datePicker;
    @FXML private TableView<AttendanceRow> markingTable;
    @FXML private TableColumn<AttendanceRow, String> rollCol;
    @FXML private TableColumn<AttendanceRow, String> nameCol;
    @FXML private TableColumn<AttendanceRow, AttendanceStatus> statusCol;
    @FXML private TableColumn<AttendanceRow, String> remarksCol;
    @FXML private VBox alertsBox;
    @FXML private Label alertsLabel;

    @FXML private VBox studentViewBox;
    @FXML private Label studentPercentageLabel;
    @FXML private TableView<Attendance> studentHistoryTable;
    @FXML private TableColumn<Attendance, String> histDateCol;
    @FXML private TableColumn<Attendance, String> histSubjectCol;
    @FXML private TableColumn<Attendance, String> histStatusCol;
    @FXML private TableColumn<Attendance, String> histRemarksCol;

    private final Map<ObjectId, String> subjectNames = new HashMap<>();
    private final ObservableList<AttendanceRow> rows = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        boolean isStudent = SessionManager.getInstance().hasRole(Role.STUDENT);
        teacherAdminControls.setVisible(!isStudent);
        teacherAdminControls.setManaged(!isStudent);
        markingTable.setVisible(!isStudent);
        markingTable.setManaged(!isStudent);
        alertsBox.setVisible(!isStudent);
        alertsBox.setManaged(!isStudent);

        studentViewBox.setVisible(isStudent);
        studentViewBox.setManaged(isStudent);

        ServiceRegistry.getInstance().getAcademicService().listSubjects()
                .forEach(s -> subjectNames.put(s.getId(), s.getCode() + " - " + s.getName()));

        if (isStudent) {
            setupStudentHistory();
        } else {
            setupTeacherAdminView();
        }
    }

    private void setupTeacherAdminView() {
        datePicker.setValue(LocalDate.now());
        markingTable.setEditable(true);
        markingTable.setItems(rows);

        rollCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRollNumber()));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStudentName()));
        statusCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getStatus()));
        statusCol.setCellFactory(col -> new TableCell<>() {
            private final ComboBox<AttendanceStatus> combo = new ComboBox<>(
                    FXCollections.observableArrayList(AttendanceStatus.values()));
            {
                combo.setOnAction(e -> {
                    AttendanceRow row = getTableRow() != null ? getTableRow().getItem() : null;
                    if (row != null) {
                        row.setStatus(combo.getValue());
                    }
                });
            }
            @Override
            protected void updateItem(AttendanceStatus item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                } else {
                    combo.setValue(item);
                    setGraphic(combo);
                }
            }
        });
        remarksCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRemarks()));
        remarksCol.setCellFactory(TextFieldTableCell.forTableColumn());
        remarksCol.setOnEditCommit(evt -> evt.getRowValue().setRemarks(evt.getNewValue()));

        List<ClassSection> classes = ServiceRegistry.getInstance().getAcademicService().listClassesForCurrentUser();
        classCombo.setItems(FXCollections.observableArrayList(classes));
        classCombo.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });
        if (!classes.isEmpty()) {
            classCombo.setValue(classes.get(0));
        }

        List<Subject> subjects = new ArrayList<>();
        Subject daily = new Subject();
        daily.setName("Daily (All Subjects)");
        subjects.add(daily);
        subjects.addAll(ServiceRegistry.getInstance().getAcademicService().listSubjects());
        subjectCombo.setItems(FXCollections.observableArrayList(subjects));
        subjectCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Subject s) { return s == null ? "" : s.getName(); }
            @Override public Subject fromString(String s) { return null; }
        });
        subjectCombo.setValue(daily);

        handleLoadSession();
        refreshLowAttendanceAlerts();
    }

    @FXML
    private void handleLoadSession() {
        ClassSection cs = classCombo.getValue();
        LocalDate date = datePicker.getValue();
        if (cs == null || date == null) {
            return;
        }
        try {
            Subject subj = subjectCombo.getValue();
            ObjectId subjId = (subj != null && subj.getId() != null) ? subj.getId() : null;

            List<Student> students = ServiceRegistry.getInstance().getStudentService()
                    .searchStudents(null, null, null, cs.getId());
            List<Attendance> existing = ServiceRegistry.getInstance().getAttendanceService()
                    .getClassAttendanceForDate(cs.getId(), date, subjId);

            Map<ObjectId, Attendance> byStudent = new HashMap<>();
            existing.forEach(a -> byStudent.put(a.getStudentId(), a));

            rows.clear();
            for (Student st : students) {
                Attendance a = byStudent.get(st.getId());
                AttendanceStatus stStatus = a != null ? a.getStatus() : AttendanceStatus.PRESENT;
                String rem = a != null && a.getRemarks() != null ? a.getRemarks() : "";
                rows.add(new AttendanceRow(st.getId(), st.getRollNumber(), st.getFullName(), stStatus, rem));
            }
            refreshLowAttendanceAlerts();
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Attendance Error", ex.getMessage());
        }
    }

    @FXML
    private void handleMarkAllPresent() {
        rows.forEach(r -> r.setStatus(AttendanceStatus.PRESENT));
        markingTable.refresh();
    }

    @FXML
    private void handleSaveAttendance() {
        ClassSection cs = classCombo.getValue();
        LocalDate date = datePicker.getValue();
        if (cs == null || date == null) {
            AlertUtil.showWarning("Selection Required", "Select class and date first.");
            return;
        }
        try {
            Subject subj = subjectCombo.getValue();
            ObjectId subjId = (subj != null && subj.getId() != null) ? subj.getId() : null;
            List<Attendance> payload = new ArrayList<>();
            for (AttendanceRow row : rows) {
                Attendance a = new Attendance();
                a.setStudentId(row.getStudentId());
                a.setStatus(row.getStatus());
                a.setRemarks(row.getRemarks());
                payload.add(a);
            }
            ServiceRegistry.getInstance().getAttendanceService()
                    .markBulkAttendance(cs.getId(), subjId, date, payload);
            AlertUtil.showInfo("Attendance Saved", "Saved attendance for " + payload.size() + " student(s).");
            refreshLowAttendanceAlerts();
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Save Failed", ex.getMessage());
        }
    }

    private void refreshLowAttendanceAlerts() {
        try {
            ClassSection cs = classCombo.getValue();
            List<AttendanceService.LowAttendanceAlert> alerts = ServiceRegistry.getInstance()
                    .getAttendanceService()
                    .getLowAttendanceAlerts(cs != null ? cs.getId() : null);
            double threshold = ServiceRegistry.getInstance().getSettingsService()
                    .getSettings().getAttendanceThresholdPercent();
            if (alerts.isEmpty()) {
                alertsLabel.setText("No students below the " + threshold + "% attendance threshold.");
            } else {
                StringBuilder sb = new StringBuilder("Low Attendance (<" + threshold + "%): ");
                for (int i = 0; i < alerts.size(); i++) {
                    var a = alerts.get(i);
                    if (i > 0) sb.append(" | ");
                    sb.append(a.rollNumber()).append(" ").append(a.studentName())
                            .append(" (").append(a.percentage()).append("%)");
                }
                alertsLabel.setText(sb.toString());
            }
        } catch (Exception ignored) {
        }
    }

    private void setupStudentHistory() {
        histDateCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getDate())));
        histSubjectCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getSubjectId() != null
                        ? subjectNames.getOrDefault(c.getValue().getSubjectId(), "Subject")
                        : "Daily"));
        histStatusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        histRemarksCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRemarks()));

        ServiceRegistry.getInstance().getStudentService().findByCurrentUser().ifPresent(st -> {
            List<Attendance> list = ServiceRegistry.getInstance().getAttendanceService().getStudentAttendance(st.getId());
            double pct = ServiceRegistry.getInstance().getAttendanceService().calculateAttendancePercentage(list);
            studentPercentageLabel.setText("Overall Attendance: " + pct + "% (" + list.size() + " sessions)");
            studentHistoryTable.setItems(FXCollections.observableArrayList(list));
        });
    }

    public static class AttendanceRow {
        private final ObjectId studentId;
        private final String rollNumber;
        private final String studentName;
        private AttendanceStatus status;
        private String remarks;

        public AttendanceRow(ObjectId studentId, String rollNumber, String studentName,
                             AttendanceStatus status, String remarks) {
            this.studentId = studentId;
            this.rollNumber = rollNumber;
            this.studentName = studentName;
            this.status = status;
            this.remarks = remarks;
        }

        public ObjectId getStudentId() { return studentId; }
        public String getRollNumber() { return rollNumber; }
        public String getStudentName() { return studentName; }
        public AttendanceStatus getStatus() { return status; }
        public void setStatus(AttendanceStatus status) { this.status = status; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
    }
}
