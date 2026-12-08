package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.EnrollmentRecord;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.model.Guardian;
import com.edusphere.sms.model.Mark;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.StudentService;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.CsvUtil;
import com.edusphere.sms.util.NavigationManager;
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
import javafx.scene.control.Pagination;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import org.bson.types.ObjectId;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for student directory, search/filter/pagination, Teacher & Admin student controls
 * (edit student contact/guardian/status, store marks for specific student, view full profile & marks, CSV export/import).
 */
public class StudentsController {

    private static final int PAGE_SIZE = 15;

    @FXML private TextField searchField;
    @FXML private ComboBox<ClassSection> classFilterCombo;
    @FXML private ComboBox<Department> deptFilterCombo;
    @FXML private TableView<Student> studentsTable;
    @FXML private TableColumn<Student, String> rollCol;
    @FXML private TableColumn<Student, String> nameCol;
    @FXML private TableColumn<Student, String> emailCol;
    @FXML private TableColumn<Student, String> phoneCol;
    @FXML private TableColumn<Student, String> classCol;
    @FXML private TableColumn<Student, String> guardianCol;
    @FXML private TableColumn<Student, String> statusCol;
    @FXML private Pagination pagination;
    @FXML private HBox adminActionBar;
    @FXML private HBox teacherManageBar;
    @FXML private Label countLabel;

    private final Map<ObjectId, String> classNames = new HashMap<>();
    private final Map<ObjectId, String> subjectNames = new HashMap<>();
    private final Map<ObjectId, String> examNames = new HashMap<>();
    private List<Student> students = new ArrayList<>();

    @FXML
    public void initialize() {
        boolean isAdmin = SessionManager.getInstance().hasRole(Role.ADMIN);
        boolean isTeacherOrAdmin = isAdmin || SessionManager.getInstance().hasRole(Role.TEACHER);
        if (adminActionBar != null) {
            adminActionBar.setVisible(isAdmin);
            adminActionBar.setManaged(isAdmin);
        }
        if (teacherManageBar != null) {
            teacherManageBar.setVisible(isTeacherOrAdmin);
            teacherManageBar.setManaged(isTeacherOrAdmin);
        }

        rollCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRollNumber()));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));
        classCol.setCellValueFactory(c -> new SimpleStringProperty(classNames.getOrDefault(c.getValue().getClassId(), "-")));
        guardianCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getGuardian() != null
                        ? c.getValue().getGuardian().getName() + " (" + c.getValue().getGuardian().getPhone() + ")"
                        : "-"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isActive() ? "ACTIVE" : "INACTIVE"));

        loadFilters();
        pagination.currentPageIndexProperty().addListener((obs, o, n) -> renderPage(n.intValue()));
        loadStudents();
    }

    @FXML
    private void handleSearch() {
        loadStudents();
    }

    @FXML
    private void handleAddStudent() {
        openStudentForm(null);
    }

    @FXML
    private void handleEditStudent() {
        Student sel = studentsTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a student to edit.");
            return;
        }
        openStudentForm(sel);
    }

    @FXML
    private void handleStoreMarkForStudent() {
        Student sel = studentsTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a student first to enter marks.");
            return;
        }
        List<Exam> exams = ServiceRegistry.getInstance().getExamMarkService().listExamsForCurrentUser().stream()
                .filter(e -> sel.getClassId() == null || sel.getClassId().equals(e.getClassId()))
                .toList();
        if (exams.isEmpty()) {
            AlertUtil.showWarning("No Exams Found",
                    "No exams are scheduled for " + classNames.getOrDefault(sel.getClassId(), "this student's class") + ".");
            return;
        }
        List<Subject> subjects = ServiceRegistry.getInstance().getAcademicService().listSubjects();
        if (subjects.isEmpty()) {
            AlertUtil.showWarning("No Subjects", "No subjects available.");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Store Mark — " + sel.getRollNumber() + " " + sel.getFullName());
        dialog.setHeaderText("Class: " + classNames.getOrDefault(sel.getClassId(), "-"));
        ButtonType saveBtn = new ButtonType("Save Mark", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        ComboBox<Exam> examCombo = new ComboBox<>(FXCollections.observableArrayList(exams));
        examCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Exam e) { return e == null ? "" : e.getName() + " (Max " + e.getMaxMarks() + ")"; }
            @Override public Exam fromString(String s) { return null; }
        });
        examCombo.setValue(exams.get(0));

        ComboBox<Subject> subjCombo = new ComboBox<>(FXCollections.observableArrayList(subjects));
        subjCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Subject s) { return s == null ? "" : s.getCode() + " - " + s.getName(); }
            @Override public Subject fromString(String s) { return null; }
        });
        subjCombo.setValue(subjects.get(0));

        TextField scoreField = new TextField();
        scoreField.setPromptText("e.g. 88");
        TextField remarksField = new TextField();
        remarksField.setPromptText("Optional remarks");

        g.addRow(0, new Label("Exam:"), examCombo);
        g.addRow(1, new Label("Subject:"), subjCombo);
        g.addRow(2, new Label("Marks Obtained:"), scoreField);
        g.addRow(3, new Label("Remarks:"), remarksField);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    double score = Double.parseDouble(scoreField.getText().trim());
                    Mark saved = ServiceRegistry.getInstance().getExamMarkService().saveMark(
                            examCombo.getValue().getId(),
                            subjCombo.getValue().getId(),
                            sel.getId(),
                            score,
                            remarksField.getText()
                    );
                    AlertUtil.showInfo("Mark Stored",
                            String.format("Saved %.1f/%.1f (%.1f%% • Grade %s • GPA %.2f) for %s.",
                                    saved.getMarksObtained(), saved.getMaxMarks(),
                                    saved.getPercentage(), saved.getGrade(), saved.getGradePoint(),
                                    sel.getFullName()));
                } catch (NumberFormatException ex) {
                    AlertUtil.showError("Invalid Score", "Please enter a valid numeric score.");
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Save Mark Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleViewDetails() {
        Student sel = studentsTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a student to view details.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Roll Number: ").append(sel.getRollNumber()).append("\n");
        sb.append("Name: ").append(sel.getFullName()).append("\n");
        sb.append("Email: ").append(sel.getEmail()).append("\n");
        sb.append("Phone: ").append(sel.getPhone()).append("\n");
        sb.append("Class: ").append(classNames.getOrDefault(sel.getClassId(), "Unassigned")).append("\n");
        sb.append("Status: ").append(sel.isActive() ? "ACTIVE" : "INACTIVE").append("\n");
        sb.append("Address: ").append(sel.getAddress()).append("\n");

        if (sel.getGuardian() != null) {
            sb.append("\n--- Guardian ---\n");
            sb.append("Name: ").append(sel.getGuardian().getName())
                    .append(" (").append(sel.getGuardian().getRelationship()).append(")\n");
            sb.append("Phone: ").append(sel.getGuardian().getPhone()).append("\n");
        }

        List<Attendance> attList = ServiceRegistry.getInstance().getAttendanceService().getStudentAttendance(sel.getId());
        double attPct = ServiceRegistry.getInstance().getAttendanceService().calculateAttendancePercentage(attList);
        sb.append("\n--- Attendance Summary ---\n");
        sb.append(String.format("Attendance: %.1f%% (%d sessions)\n", attPct, attList.size()));

        List<Mark> marks = ServiceRegistry.getInstance().getExamMarkService().getMarksForStudent(sel.getId());
        sb.append("\n--- Marks & Grades ---\n");
        if (marks.isEmpty()) {
            sb.append("No marks recorded yet.\n");
        } else {
            for (Mark m : marks) {
                sb.append(String.format("• %s | %s: %.1f/%.1f (%.1f%% | %s)\n",
                        examNames.getOrDefault(m.getExamId(), "Exam"),
                        subjectNames.getOrDefault(m.getSubjectId(), "Subject"),
                        m.getMarksObtained(), m.getMaxMarks(), m.getPercentage(), m.getGrade()));
            }
        }

        sb.append("\n--- Enrollment History ---\n");
        for (EnrollmentRecord rec : sel.getEnrollmentHistory()) {
            sb.append("• ").append(rec.getAcademicYear())
                    .append(" | ").append(rec.getClassName())
                    .append(" | Sem ").append(rec.getSemester())
                    .append(" | ").append(rec.getStatus()).append("\n");
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Student Profile & Marks — " + sel.getRollNumber());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        TextArea area = new TextArea(sb.toString());
        area.setEditable(false);
        area.setPrefSize(520, 400);
        dialog.getDialogPane().setContent(area);
        dialog.showAndWait();
    }

    @FXML
    private void handleExportCsv() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Students CSV");
        chooser.setInitialFileName("students_export.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = chooser.showSaveDialog(NavigationManager.getInstance().getPrimaryStage());
        if (file == null) {
            return;
        }
        try {
            List<List<String>> rows = new ArrayList<>();
            for (Student s : students) {
                rows.add(List.of(
                        s.getRollNumber(),
                        s.getFullName(),
                        s.getEmail(),
                        s.getPhone(),
                        classNames.getOrDefault(s.getClassId(), "-"),
                        s.getGuardian() != null ? s.getGuardian().getName() : "",
                        s.getGuardian() != null ? s.getGuardian().getPhone() : "",
                        s.isActive() ? "ACTIVE" : "INACTIVE"
                ));
            }
            CsvUtil.writeCsv(file,
                    List.of("Roll No", "Full Name", "Email", "Phone", "Class", "Guardian", "Guardian Phone", "Status"),
                    rows);
            AlertUtil.showInfo("Export Complete", "Exported " + rows.size() + " students to " + file.getAbsolutePath());
        } catch (Exception ex) {
            AlertUtil.showError("Export Failed", ex.getMessage());
        }
    }

    @FXML
    private void handleDeleteStudent() {
        Student sel = studentsTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a student to delete.");
            return;
        }
        if (AlertUtil.confirm("Delete Student", "Delete student " + sel.getFullName() + " (" + sel.getRollNumber() + ")?",
                "This will permanently delete the student profile and user account.")) {
            try {
                ServiceRegistry.getInstance().getStudentService().deleteStudent(sel.getId());
                loadStudents();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Blocked", ex.getMessage());
            }
        }
    }

    @FXML
    private void handleBulkImportCsv() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Import Students CSV");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = chooser.showOpenDialog(NavigationManager.getInstance().getPrimaryStage());
        if (file == null) {
            return;
        }
        try {
            StudentService.ImportResult res = ServiceRegistry.getInstance().getStudentService().importFromCsv(file);
            String msg = "Imported " + res.importedCount() + " student(s).";
            if (!res.errors().isEmpty()) {
                msg += "\n\nErrors (" + res.errors().size() + "):\n" + String.join("\n", res.errors());
            }
            AlertUtil.showInfo("CSV Import Complete", msg);
            loadStudents();
        } catch (Exception ex) {
            AlertUtil.showError("Import Failed", ex.getMessage());
        }
    }

    private void openStudentForm(Student existing) {
        boolean isNew = existing == null;
        boolean isTeacher = SessionManager.getInstance().hasRole(Role.TEACHER);
        Student target = isNew ? new Student() : existing;

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(isNew ? "Add Student" : "Edit Student — " + target.getRollNumber());
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(8);
        g.setPadding(new Insets(16));

        TextField roll = new TextField(target.getRollNumber());
        roll.setDisable(!isNew);
        TextField first = new TextField(target.getFirstName());
        TextField last = new TextField(target.getLastName());
        TextField email = new TextField(target.getEmail());
        TextField phone = new TextField(target.getPhone());
        DatePicker dob = new DatePicker(target.getDateOfBirth() != null ? target.getDateOfBirth() : LocalDate.of(2005, 1, 1));
        ComboBox<String> gender = new ComboBox<>(FXCollections.observableArrayList("Male", "Female", "Other"));
        gender.setValue(target.getGender() != null ? target.getGender() : "Male");
        TextField address = new TextField(target.getAddress());
        TextField photoPath = new TextField(target.getPhotoPath());
        Button browsePhoto = new Button("Browse...");
        browsePhoto.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
            File img = fc.showOpenDialog(NavigationManager.getInstance().getPrimaryStage());
            if (img != null) {
                photoPath.setText(img.getAbsolutePath());
            }
        });

        List<ClassSection> classes = ServiceRegistry.getInstance().getAcademicService().listClasses();
        ComboBox<ClassSection> classCombo = new ComboBox<>(FXCollections.observableArrayList(classes));
        classCombo.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });
        if (target.getClassId() != null) {
            classes.stream().filter(c -> c.getId().equals(target.getClassId())).findFirst().ifPresent(classCombo::setValue);
        }
        classCombo.setDisable(isTeacher);

        CheckBox activeCheck = new CheckBox("Active Student");
        activeCheck.setSelected(target.isActive());

        Guardian gObj = target.getGuardian() != null ? target.getGuardian() : new Guardian();
        TextField gName = new TextField(gObj.getName());
        TextField gRel = new TextField(gObj.getRelationship() != null ? gObj.getRelationship() : "Parent");
        TextField gPhone = new TextField(gObj.getPhone());

        TextField username = new TextField();
        PasswordField tempPass = new PasswordField();

        g.addRow(0, new Label("Roll Number:"), roll);
        g.addRow(1, new Label("First Name:"), first);
        g.addRow(2, new Label("Last Name:"), last);
        g.addRow(3, new Label("Email:"), email);
        g.addRow(4, new Label("Phone:"), phone);
        g.addRow(5, new Label("Date of Birth:"), dob);
        g.addRow(6, new Label("Gender:"), gender);
        g.addRow(7, new Label("Address:"), address);
        g.addRow(8, new Label("Class / Section:"), classCombo);
        g.addRow(9, new Label("Photo:"), new HBox(6, photoPath, browsePhoto));
        g.addRow(10, new Label("Guardian Name:"), gName);
        g.addRow(11, new Label("Guardian Relation:"), gRel);
        g.addRow(12, new Label("Guardian Phone:"), gPhone);
        g.add(activeCheck, 1, 13);
        if (isNew) {
            g.addRow(14, new Label("Login Username:"), username);
            g.addRow(15, new Label("Initial Password:"), tempPass);
        }
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    target.setRollNumber(roll.getText());
                    target.setFirstName(first.getText());
                    target.setLastName(last.getText());
                    target.setEmail(email.getText());
                    target.setPhone(phone.getText());
                    target.setDateOfBirth(dob.getValue());
                    target.setGender(gender.getValue());
                    target.setAddress(address.getText());
                    target.setPhotoPath(photoPath.getText());
                    target.setActive(activeCheck.isSelected());
                    if (!isTeacher) {
                        ClassSection selClass = classCombo.getValue();
                        if (selClass != null) {
                            target.setClassId(selClass.getId());
                            target.setCourseId(selClass.getCourseId());
                            target.setDepartmentId(selClass.getDepartmentId());
                            target.setAcademicYearId(selClass.getAcademicYearId());
                        }
                    }
                    target.setGuardian(new Guardian(gName.getText(), gRel.getText(), gPhone.getText(), "", address.getText()));

                    if (isNew) {
                        ServiceRegistry.getInstance().getStudentService()
                                .createStudent(target, username.getText(), tempPass.getText());
                    } else {
                        ServiceRegistry.getInstance().getStudentService().updateStudent(target);
                    }
                    loadStudents();
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Save Student Failed", ex.getMessage());
                }
            }
        });
    }

    private void loadFilters() {
        try {
            List<ClassSection> classes = ServiceRegistry.getInstance().getAcademicService().listClassesForCurrentUser();
            classNames.clear();
            classes.forEach(c -> classNames.put(c.getId(), c.getName()));

            ServiceRegistry.getInstance().getAcademicService().listSubjects()
                    .forEach(s -> subjectNames.put(s.getId(), s.getCode() + " - " + s.getName()));
            ServiceRegistry.getInstance().getExamMarkService().listExamsForCurrentUser()
                    .forEach(e -> examNames.put(e.getId(), e.getName()));

            List<ClassSection> classItems = new ArrayList<>();
            ClassSection allClass = new ClassSection();
            allClass.setName("All Classes");
            classItems.add(allClass);
            classItems.addAll(classes);
            classFilterCombo.setItems(FXCollections.observableArrayList(classItems));
            classFilterCombo.setConverter(new StringConverter<>() {
                @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
                @Override public ClassSection fromString(String s) { return null; }
            });
            classFilterCombo.setValue(allClass);

            List<Department> depts = ServiceRegistry.getInstance().getAcademicService().listDepartments();
            List<Department> deptItems = new ArrayList<>();
            Department allDept = new Department();
            allDept.setName("All Departments");
            deptItems.add(allDept);
            deptItems.addAll(depts);
            deptFilterCombo.setItems(FXCollections.observableArrayList(deptItems));
            deptFilterCombo.setConverter(new StringConverter<>() {
                @Override public String toString(Department d) { return d == null ? "" : d.getName(); }
                @Override public Department fromString(String s) { return null; }
            });
            deptFilterCombo.setValue(allDept);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Filter Load Error", ex.getMessage());
        }
    }

    private void loadStudents() {
        try {
            ClassSection selClass = classFilterCombo.getValue();
            Department selDept = deptFilterCombo.getValue();
            ObjectId classId = (selClass != null && selClass.getId() != null) ? selClass.getId() : null;
            ObjectId deptId = (selDept != null && selDept.getId() != null) ? selDept.getId() : null;

            students = ServiceRegistry.getInstance().getStudentService()
                    .searchStudents(searchField.getText(), deptId, null, classId);
            if (countLabel != null) {
                countLabel.setText(students.size() + " student(s)");
            }
            int pages = Math.max(1, (int) Math.ceil((double) students.size() / PAGE_SIZE));
            pagination.setPageCount(pages);
            pagination.setCurrentPageIndex(0);
            renderPage(0);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Students Failed", ex.getMessage());
        }
    }

    private void renderPage(int pageIndex) {
        int from = pageIndex * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, students.size());
        studentsTable.setItems(from >= students.size()
                ? FXCollections.observableArrayList()
                : FXCollections.observableArrayList(students.subList(from, to)));
    }
}
