package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Pagination;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;
import org.bson.types.ObjectId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Controller for teacher directory, qualification details, and subject assignments.
 */
public class TeachersController {

    private static final int PAGE_SIZE = 15;

    @FXML private TextField searchField;
    @FXML private ComboBox<Department> deptFilterCombo;
    @FXML private TableView<Teacher> teachersTable;
    @FXML private TableColumn<Teacher, String> empIdCol;
    @FXML private TableColumn<Teacher, String> nameCol;
    @FXML private TableColumn<Teacher, String> emailCol;
    @FXML private TableColumn<Teacher, String> phoneCol;
    @FXML private TableColumn<Teacher, String> deptCol;
    @FXML private TableColumn<Teacher, String> qualCol;
    @FXML private TableColumn<Teacher, String> subjectsCol;
    @FXML private Pagination pagination;
    @FXML private HBox adminActionBar;

    private final Map<ObjectId, String> deptNames = new HashMap<>();
    private final Map<ObjectId, String> subjectNames = new HashMap<>();
    private List<Teacher> teachers = new ArrayList<>();

    @FXML
    public void initialize() {
        boolean isAdmin = SessionManager.getInstance().hasRole(Role.ADMIN);
        if (adminActionBar != null) {
            adminActionBar.setVisible(isAdmin);
            adminActionBar.setManaged(isAdmin);
        }

        empIdCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmployeeId()));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));
        deptCol.setCellValueFactory(c -> new SimpleStringProperty(deptNames.getOrDefault(c.getValue().getDepartmentId(), "-")));
        qualCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getQualification()));
        subjectsCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getAssignedSubjectIds().stream()
                        .map(id -> subjectNames.getOrDefault(id, id.toHexString()))
                        .collect(Collectors.joining(", "))
        ));

        loadLookups();
        pagination.currentPageIndexProperty().addListener((obs, o, n) -> renderPage(n.intValue()));
        loadTeachers();
    }

    @FXML
    private void handleSearch() {
        loadTeachers();
    }

    @FXML
    private void handleAddTeacher() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Teacher");
        ButtonType saveBtn = new ButtonType("Create Teacher", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        TextField empId = new TextField();
        TextField first = new TextField();
        TextField last = new TextField();
        TextField email = new TextField();
        TextField phone = new TextField();
        TextField qual = new TextField();
        TextField spec = new TextField();
        ComboBox<Department> deptCombo = new ComboBox<>(FXCollections.observableArrayList(
                ServiceRegistry.getInstance().getAcademicService().listDepartments()));
        deptCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Department d) { return d == null ? "" : d.getName(); }
            @Override public Department fromString(String s) { return null; }
        });
        DatePicker joining = new DatePicker(LocalDate.now());
        TextField username = new TextField();
        PasswordField tempPass = new PasswordField();

        g.addRow(0, new Label("Employee ID:"), empId);
        g.addRow(1, new Label("First Name:"), first);
        g.addRow(2, new Label("Last Name:"), last);
        g.addRow(3, new Label("Email:"), email);
        g.addRow(4, new Label("Phone:"), phone);
        g.addRow(5, new Label("Department:"), deptCombo);
        g.addRow(6, new Label("Qualification:"), qual);
        g.addRow(7, new Label("Specialization:"), spec);
        g.addRow(8, new Label("Joining Date:"), joining);
        g.addRow(9, new Label("Login Username:"), username);
        g.addRow(10, new Label("Initial Password:"), tempPass);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    Teacher t = new Teacher();
                    t.setEmployeeId(empId.getText());
                    t.setFirstName(first.getText());
                    t.setLastName(last.getText());
                    t.setEmail(email.getText());
                    t.setPhone(phone.getText());
                    t.setDepartmentId(deptCombo.getValue() != null ? deptCombo.getValue().getId() : null);
                    t.setQualification(qual.getText());
                    t.setSpecialization(spec.getText());
                    t.setJoiningDate(joining.getValue());
                    ServiceRegistry.getInstance().getTeacherService()
                            .createTeacher(t, username.getText(), tempPass.getText());
                    loadTeachers();
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Create Teacher Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleEditTeacher() {
        Teacher selected = teachersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.showWarning("Selection Required", "Select a teacher first.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Teacher — " + selected.getEmployeeId());
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        TextField first = new TextField(selected.getFirstName());
        TextField last = new TextField(selected.getLastName());
        TextField email = new TextField(selected.getEmail());
        TextField phone = new TextField(selected.getPhone());
        TextField qual = new TextField(selected.getQualification());
        TextField spec = new TextField(selected.getSpecialization());
        g.addRow(0, new Label("First Name:"), first);
        g.addRow(1, new Label("Last Name:"), last);
        g.addRow(2, new Label("Email:"), email);
        g.addRow(3, new Label("Phone:"), phone);
        g.addRow(4, new Label("Qualification:"), qual);
        g.addRow(5, new Label("Specialization:"), spec);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    selected.setFirstName(first.getText());
                    selected.setLastName(last.getText());
                    selected.setEmail(email.getText());
                    selected.setPhone(phone.getText());
                    selected.setQualification(qual.getText());
                    selected.setSpecialization(spec.getText());
                    ServiceRegistry.getInstance().getTeacherService().updateTeacher(selected);
                    loadTeachers();
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Update Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleDeleteTeacher() {
        Teacher selected = teachersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.showWarning("Selection Required", "Select a teacher to delete.");
            return;
        }
        if (AlertUtil.confirm("Delete Teacher", "Delete teacher " + selected.getFullName() + "?",
                "This removes both the teacher profile and linked login account.")) {
            try {
                ServiceRegistry.getInstance().getTeacherService().deleteTeacher(selected.getId());
                loadTeachers();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Blocked", ex.getMessage());
            }
        }
    }

    private void loadLookups() {
        try {
            List<Department> depts = ServiceRegistry.getInstance().getAcademicService().listDepartments();
            deptNames.clear();
            depts.forEach(d -> deptNames.put(d.getId(), d.getName()));

            List<Department> filterItems = new ArrayList<>();
            Department all = new Department();
            all.setName("All Departments");
            filterItems.add(all);
            filterItems.addAll(depts);
            deptFilterCombo.setItems(FXCollections.observableArrayList(filterItems));
            deptFilterCombo.setConverter(new StringConverter<>() {
                @Override public String toString(Department d) { return d == null ? "" : d.getName(); }
                @Override public Department fromString(String s) { return null; }
            });
            deptFilterCombo.setValue(all);

            List<Subject> subjects = ServiceRegistry.getInstance().getAcademicService().listSubjects();
            subjectNames.clear();
            subjects.forEach(s -> subjectNames.put(s.getId(), s.getCode() + " - " + s.getName()));
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Lookup Error", ex.getMessage());
        }
    }

    private void loadTeachers() {
        try {
            Department selDept = deptFilterCombo.getValue();
            ObjectId deptId = (selDept != null && selDept.getId() != null) ? selDept.getId() : null;
            teachers = ServiceRegistry.getInstance().getTeacherService().searchTeachers(searchField.getText(), deptId);
            int pages = Math.max(1, (int) Math.ceil((double) teachers.size() / PAGE_SIZE));
            pagination.setPageCount(pages);
            pagination.setCurrentPageIndex(0);
            renderPage(0);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Teachers Failed", ex.getMessage());
        }
    }

    private void renderPage(int pageIndex) {
        int from = pageIndex * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, teachers.size());
        teachersTable.setItems(from >= teachers.size()
                ? FXCollections.observableArrayList()
                : FXCollections.observableArrayList(teachers.subList(from, to)));
    }
}
