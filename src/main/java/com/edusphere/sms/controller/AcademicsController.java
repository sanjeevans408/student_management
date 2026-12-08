package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.AcademicYear;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Course;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.service.AcademicService;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;
import org.bson.types.ObjectId;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for Departments, Courses, Subjects, Classes/Sections, and Academic Years.
 */
public class AcademicsController {

    // Departments
    @FXML private TableView<Department> deptTable;
    @FXML private TableColumn<Department, String> deptCodeCol;
    @FXML private TableColumn<Department, String> deptNameCol;
    @FXML private TableColumn<Department, String> deptDescCol;
    @FXML private HBox deptAdminBar;

    // Courses
    @FXML private TableView<Course> courseTable;
    @FXML private TableColumn<Course, String> courseCodeCol;
    @FXML private TableColumn<Course, String> courseNameCol;
    @FXML private TableColumn<Course, String> courseDeptCol;
    @FXML private TableColumn<Course, Number> courseSemCol;
    @FXML private TableColumn<Course, Number> courseCredCol;
    @FXML private HBox courseAdminBar;

    // Subjects
    @FXML private TableView<Subject> subjectTable;
    @FXML private TableColumn<Subject, String> subCodeCol;
    @FXML private TableColumn<Subject, String> subNameCol;
    @FXML private TableColumn<Subject, String> subCourseCol;
    @FXML private TableColumn<Subject, Number> subSemCol;
    @FXML private TableColumn<Subject, Number> subCredCol;
    @FXML private TableColumn<Subject, String> subTeacherCol;
    @FXML private HBox subjectAdminBar;

    // Classes
    @FXML private TableView<ClassSection> classTable;
    @FXML private TableColumn<ClassSection, String> classNameCol;
    @FXML private TableColumn<ClassSection, String> classCourseCol;
    @FXML private TableColumn<ClassSection, String> classYearCol;
    @FXML private TableColumn<ClassSection, Number> classSemCol;
    @FXML private TableColumn<ClassSection, String> classTeacherCol;
    @FXML private TableColumn<ClassSection, Number> classCapCol;
    @FXML private HBox classAdminBar;

    // Academic Years
    @FXML private TableView<AcademicYear> yearTable;
    @FXML private TableColumn<AcademicYear, String> yearNameCol;
    @FXML private TableColumn<AcademicYear, String> yearStartCol;
    @FXML private TableColumn<AcademicYear, String> yearEndCol;
    @FXML private TableColumn<AcademicYear, String> yearCurrentCol;
    @FXML private Button addYearButton;

    private final Map<ObjectId, String> deptNames = new HashMap<>();
    private final Map<ObjectId, String> courseNames = new HashMap<>();
    private final Map<ObjectId, String> teacherNames = new HashMap<>();
    private final Map<ObjectId, String> yearNames = new HashMap<>();

    @FXML
    public void initialize() {
        boolean isAdmin = SessionManager.getInstance().hasRole(Role.ADMIN);
        setBarVisible(deptAdminBar, isAdmin);
        setBarVisible(courseAdminBar, isAdmin);
        setBarVisible(subjectAdminBar, isAdmin);
        setBarVisible(classAdminBar, isAdmin);
        if (addYearButton != null) {
            addYearButton.setVisible(isAdmin);
            addYearButton.setManaged(isAdmin);
        }

        setupColumns();
        refreshAll();
    }

    private void setupColumns() {
        deptCodeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCode()));
        deptNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        deptDescCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDescription()));

        courseCodeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCode()));
        courseNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        courseDeptCol.setCellValueFactory(c -> new SimpleStringProperty(deptNames.getOrDefault(c.getValue().getDepartmentId(), "-")));
        courseSemCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getDurationSemesters()));
        courseCredCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getTotalCredits()));

        subCodeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCode()));
        subNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        subCourseCol.setCellValueFactory(c -> new SimpleStringProperty(courseNames.getOrDefault(c.getValue().getCourseId(), "-")));
        subSemCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getSemester()));
        subCredCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getCredits()));
        subTeacherCol.setCellValueFactory(c -> new SimpleStringProperty(teacherNames.getOrDefault(c.getValue().getTeacherId(), "Unassigned")));

        classNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        classCourseCol.setCellValueFactory(c -> new SimpleStringProperty(courseNames.getOrDefault(c.getValue().getCourseId(), "-")));
        classYearCol.setCellValueFactory(c -> new SimpleStringProperty(yearNames.getOrDefault(c.getValue().getAcademicYearId(), "-")));
        classSemCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getSemester()));
        classTeacherCol.setCellValueFactory(c -> new SimpleStringProperty(teacherNames.getOrDefault(c.getValue().getClassTeacherId(), "Unassigned")));
        classCapCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getCapacity()));

        yearNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        yearStartCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getStartDate())));
        yearEndCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getEndDate())));
        yearCurrentCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isCurrent() ? "CURRENT" : "Archived"));
    }

    public void refreshAll() {
        try {
            AcademicService ac = ServiceRegistry.getInstance().getAcademicService();
            List<Department> depts = ac.listDepartments();
            List<Course> courses = ac.listCourses();
            List<Subject> subjects = ac.listSubjects();
            List<AcademicYear> years = ac.listAcademicYears();
            List<ClassSection> classes = ac.listClassesForCurrentUser();
            List<Teacher> teachers = ServiceRegistry.getInstance().getTeacherService().searchTeachers(null, null);

            deptNames.clear();
            depts.forEach(d -> deptNames.put(d.getId(), d.getName()));
            courseNames.clear();
            courses.forEach(c -> courseNames.put(c.getId(), c.getName()));
            yearNames.clear();
            years.forEach(y -> yearNames.put(y.getId(), y.getName()));
            teacherNames.clear();
            teachers.forEach(t -> teacherNames.put(t.getId(), t.getFullName()));

            deptTable.setItems(FXCollections.observableArrayList(depts));
            courseTable.setItems(FXCollections.observableArrayList(courses));
            subjectTable.setItems(FXCollections.observableArrayList(subjects));
            classTable.setItems(FXCollections.observableArrayList(classes));
            yearTable.setItems(FXCollections.observableArrayList(years));
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Error", ex.getMessage());
        }
    }

    @FXML
    private void handleAddDepartment() {
        openDepartmentDialog(new Department());
    }

    @FXML
    private void handleEditDepartment() {
        Department sel = deptTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a department first.");
            return;
        }
        openDepartmentDialog(sel);
    }

    @FXML
    private void handleDeleteDepartment() {
        Department sel = deptTable.getSelectionModel().getSelectedItem();
        if (sel != null && AlertUtil.confirm("Delete Department", "Delete " + sel.getName() + "?", "This cannot be undone.")) {
            try {
                ServiceRegistry.getInstance().getAcademicService().deleteDepartment(sel.getId());
                refreshAll();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Error", ex.getMessage());
            }
        }
    }

    @FXML
    private void handleAddCourse() {
        openCourseDialog(new Course());
    }

    @FXML
    private void handleDeleteCourse() {
        Course sel = courseTable.getSelectionModel().getSelectedItem();
        if (sel != null && AlertUtil.confirm("Delete Course", "Delete " + sel.getName() + "?", "This cannot be undone.")) {
            try {
                ServiceRegistry.getInstance().getAcademicService().deleteCourse(sel.getId());
                refreshAll();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Error", ex.getMessage());
            }
        }
    }

    @FXML
    private void handleAddSubject() {
        openSubjectDialog(new Subject());
    }

    @FXML
    private void handleDeleteSubject() {
        Subject sel = subjectTable.getSelectionModel().getSelectedItem();
        if (sel != null && AlertUtil.confirm("Delete Subject", "Delete " + sel.getName() + "?", "This cannot be undone.")) {
            try {
                ServiceRegistry.getInstance().getAcademicService().deleteSubject(sel.getId());
                refreshAll();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Error", ex.getMessage());
            }
        }
    }

    @FXML
    private void handleAddClass() {
        openClassDialog(new ClassSection());
    }

    @FXML
    private void handleDeleteClass() {
        ClassSection sel = classTable.getSelectionModel().getSelectedItem();
        if (sel != null && AlertUtil.confirm("Delete Class", "Delete " + sel.getName() + "?", "This cannot be undone.")) {
            try {
                ServiceRegistry.getInstance().getAcademicService().deleteClassSection(sel.getId());
                refreshAll();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Error", ex.getMessage());
            }
        }
    }

    @FXML
    private void handleAddAcademicYear() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Academic Year");
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);
        GridPane g = buildGrid();
        TextField name = new TextField();
        name.setPromptText("e.g. 2027-2028");
        DatePicker start = new DatePicker();
        DatePicker end = new DatePicker();
        CheckBox current = new CheckBox("Set as current academic year");
        g.addRow(0, new Label("Name:"), name);
        g.addRow(1, new Label("Start Date:"), start);
        g.addRow(2, new Label("End Date:"), end);
        g.add(current, 1, 3);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    AcademicYear ay = new AcademicYear();
                    ay.setName(name.getText());
                    ay.setStartDate(start.getValue());
                    ay.setEndDate(end.getValue());
                    ay.setCurrent(current.isSelected());
                    ay.setActive(true);
                    ServiceRegistry.getInstance().getAcademicService().saveAcademicYear(ay);
                    refreshAll();
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Save Failed", ex.getMessage());
                }
            }
        });
    }

    private void openDepartmentDialog(Department dept) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(dept.getId() == null ? "Add Department" : "Edit Department");
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = buildGrid();
        TextField code = new TextField(dept.getCode());
        TextField name = new TextField(dept.getName());
        TextField desc = new TextField(dept.getDescription());
        g.addRow(0, new Label("Code:"), code);
        g.addRow(1, new Label("Name:"), name);
        g.addRow(2, new Label("Description:"), desc);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    dept.setCode(code.getText());
                    dept.setName(name.getText());
                    dept.setDescription(desc.getText());
                    ServiceRegistry.getInstance().getAcademicService().saveDepartment(dept);
                    refreshAll();
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Save Failed", ex.getMessage());
                }
            }
        });
    }

    private void openCourseDialog(Course course) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Course");
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = buildGrid();
        TextField code = new TextField();
        TextField name = new TextField();
        ComboBox<Department> deptCombo = new ComboBox<>(FXCollections.observableArrayList(deptTable.getItems()));
        deptCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Department d) { return d == null ? "" : d.getName(); }
            @Override public Department fromString(String s) { return null; }
        });
        TextField sem = new TextField("8");
        TextField credits = new TextField("120");
        g.addRow(0, new Label("Code:"), code);
        g.addRow(1, new Label("Name:"), name);
        g.addRow(2, new Label("Department:"), deptCombo);
        g.addRow(3, new Label("Semesters:"), sem);
        g.addRow(4, new Label("Credits:"), credits);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    course.setCode(code.getText());
                    course.setName(name.getText());
                    course.setDepartmentId(deptCombo.getValue() != null ? deptCombo.getValue().getId() : null);
                    course.setDurationSemesters(Integer.parseInt(sem.getText().trim()));
                    course.setTotalCredits(Integer.parseInt(credits.getText().trim()));
                    ServiceRegistry.getInstance().getAcademicService().saveCourse(course);
                    refreshAll();
                } catch (Exception ex) {
                    AlertUtil.showError("Save Failed", ex.getMessage());
                }
            }
        });
    }

    private void openSubjectDialog(Subject subject) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Subject");
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = buildGrid();
        TextField code = new TextField();
        TextField name = new TextField();
        ComboBox<Course> courseCombo = new ComboBox<>(FXCollections.observableArrayList(courseTable.getItems()));
        courseCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Course c) { return c == null ? "" : c.getName(); }
            @Override public Course fromString(String s) { return null; }
        });
        List<Teacher> teachers = ServiceRegistry.getInstance().getTeacherService().searchTeachers(null, null);
        ComboBox<Teacher> teacherCombo = new ComboBox<>(FXCollections.observableArrayList(teachers));
        teacherCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Teacher t) { return t == null ? "" : t.getFullName(); }
            @Override public Teacher fromString(String s) { return null; }
        });
        TextField sem = new TextField("1");
        TextField credits = new TextField("3");

        g.addRow(0, new Label("Code:"), code);
        g.addRow(1, new Label("Name:"), name);
        g.addRow(2, new Label("Course:"), courseCombo);
        g.addRow(3, new Label("Semester:"), sem);
        g.addRow(4, new Label("Credits:"), credits);
        g.addRow(5, new Label("Teacher:"), teacherCombo);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    subject.setCode(code.getText());
                    subject.setName(name.getText());
                    subject.setCourseId(courseCombo.getValue() != null ? courseCombo.getValue().getId() : null);
                    subject.setSemester(Integer.parseInt(sem.getText().trim()));
                    subject.setCredits(Integer.parseInt(credits.getText().trim()));
                    subject.setTeacherId(teacherCombo.getValue() != null ? teacherCombo.getValue().getId() : null);
                    ServiceRegistry.getInstance().getAcademicService().saveSubject(subject);
                    refreshAll();
                } catch (Exception ex) {
                    AlertUtil.showError("Save Failed", ex.getMessage());
                }
            }
        });
    }

    private void openClassDialog(ClassSection cs) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Class / Section");
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = buildGrid();
        TextField name = new TextField();
        name.setPromptText("e.g. CS-4A");
        ComboBox<Course> courseCombo = new ComboBox<>(FXCollections.observableArrayList(courseTable.getItems()));
        courseCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Course c) { return c == null ? "" : c.getName(); }
            @Override public Course fromString(String s) { return null; }
        });
        ComboBox<AcademicYear> yearCombo = new ComboBox<>(FXCollections.observableArrayList(yearTable.getItems()));
        yearCombo.setConverter(new StringConverter<>() {
            @Override public String toString(AcademicYear y) { return y == null ? "" : y.getName(); }
            @Override public AcademicYear fromString(String s) { return null; }
        });
        List<Teacher> teachers = ServiceRegistry.getInstance().getTeacherService().searchTeachers(null, null);
        ComboBox<Teacher> teacherCombo = new ComboBox<>(FXCollections.observableArrayList(teachers));
        teacherCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Teacher t) { return t == null ? "" : t.getFullName(); }
            @Override public Teacher fromString(String s) { return null; }
        });
        TextField sem = new TextField("1");
        TextField section = new TextField("A");
        TextField capacity = new TextField("40");

        g.addRow(0, new Label("Class Name:"), name);
        g.addRow(1, new Label("Course:"), courseCombo);
        g.addRow(2, new Label("Academic Year:"), yearCombo);
        g.addRow(3, new Label("Semester:"), sem);
        g.addRow(4, new Label("Section:"), section);
        g.addRow(5, new Label("Capacity:"), capacity);
        g.addRow(6, new Label("Class Teacher:"), teacherCombo);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    cs.setName(name.getText());
                    cs.setCourseId(courseCombo.getValue() != null ? courseCombo.getValue().getId() : null);
                    cs.setAcademicYearId(yearCombo.getValue() != null ? yearCombo.getValue().getId() : null);
                    cs.setSemester(Integer.parseInt(sem.getText().trim()));
                    cs.setSection(section.getText());
                    cs.setCapacity(Integer.parseInt(capacity.getText().trim()));
                    cs.setClassTeacherId(teacherCombo.getValue() != null ? teacherCombo.getValue().getId() : null);
                    ServiceRegistry.getInstance().getAcademicService().saveClassSection(cs);
                    refreshAll();
                } catch (Exception ex) {
                    AlertUtil.showError("Save Failed", ex.getMessage());
                }
            }
        });
    }

    private GridPane buildGrid() {
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));
        return g;
    }

    private void setBarVisible(HBox bar, boolean visible) {
        if (bar != null) {
            bar.setVisible(visible);
            bar.setManaged(visible);
        }
    }
}
