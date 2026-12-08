package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.model.Mark;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.service.ExamMarkService;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.NavigationManager;
import com.edusphere.sms.util.PdfReportUtil;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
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
 * Controller for Exams, per-student Marks Entry, automatic Grade/GPA computation,
 * Class Rank List, and Student Report Card PDF download.
 */
public class ExamsMarksController {

    @FXML private ComboBox<Exam> examCombo;
    @FXML private ComboBox<Subject> subjectCombo;
    @FXML private ComboBox<Student> studentFilterCombo;
    @FXML private Button createExamButton;
    @FXML private HBox marksEntryControls;

    @FXML private TableView<Mark> marksTable;
    @FXML private TableColumn<Mark, String> markStudentCol;
    @FXML private TableColumn<Mark, String> markSubjectCol;
    @FXML private TableColumn<Mark, Number> markObtainedCol;
    @FXML private TableColumn<Mark, Number> markMaxCol;
    @FXML private TableColumn<Mark, Number> markPctCol;
    @FXML private TableColumn<Mark, String> markGradeCol;
    @FXML private TableColumn<Mark, Number> markGpCol;

    @FXML private TableView<ExamMarkService.RankEntry> rankTable;
    @FXML private TableColumn<ExamMarkService.RankEntry, Number> rankCol;
    @FXML private TableColumn<ExamMarkService.RankEntry, String> rankRollCol;
    @FXML private TableColumn<ExamMarkService.RankEntry, String> rankNameCol;
    @FXML private TableColumn<ExamMarkService.RankEntry, Number> rankTotalCol;
    @FXML private TableColumn<ExamMarkService.RankEntry, Number> rankPctCol;
    @FXML private TableColumn<ExamMarkService.RankEntry, Number> rankGpaCol;

    @FXML private ComboBox<Student> entryStudentCombo;
    @FXML private TextField entryScoreField;
    @FXML private TextField entryRemarksField;
    @FXML private Label studentGpaSummaryLabel;
    @FXML private Button downloadReportCardButton;

    private final Map<ObjectId, String> studentNames = new HashMap<>();
    private final Map<ObjectId, String> subjectNames = new HashMap<>();
    private final Map<ObjectId, String> examNames = new HashMap<>();
    private final Map<ObjectId, String> classNames = new HashMap<>();
    private List<Student> allVisibleStudents = new ArrayList<>();

    @FXML
    public void initialize() {
        boolean isStudent = SessionManager.getInstance().hasRole(Role.STUDENT);
        if (createExamButton != null) {
            createExamButton.setVisible(!isStudent);
            createExamButton.setManaged(!isStudent);
        }
        if (marksEntryControls != null) {
            marksEntryControls.setVisible(!isStudent);
            marksEntryControls.setManaged(!isStudent);
        }
        if (studentFilterCombo != null) {
            studentFilterCombo.setVisible(!isStudent);
            studentFilterCombo.setManaged(!isStudent);
        }
        if (downloadReportCardButton != null) {
            downloadReportCardButton.setVisible(isStudent);
            downloadReportCardButton.setManaged(isStudent);
        }

        setupColumns();
        loadLookups();
        refreshStudentListsForSelectedExam();
        loadData();

        marksTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            if (n != null && !isStudent) {
                entryStudentCombo.getItems().stream()
                        .filter(s -> s.getId().equals(n.getStudentId()))
                        .findFirst()
                        .ifPresent(entryStudentCombo::setValue);
                entryScoreField.setText(String.valueOf(n.getMarksObtained()));
                entryRemarksField.setText(n.getRemarks() != null ? n.getRemarks() : "");
            }
        });
    }

    private void setupColumns() {
        markStudentCol.setCellValueFactory(c -> new SimpleStringProperty(
                studentNames.getOrDefault(c.getValue().getStudentId(), "-")));
        markSubjectCol.setCellValueFactory(c -> new SimpleStringProperty(
                subjectNames.getOrDefault(c.getValue().getSubjectId(), "-")));
        markObtainedCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getMarksObtained()));
        markMaxCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getMaxMarks()));
        markPctCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getPercentage()));
        markGradeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getGrade()));
        markGpCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getGradePoint()));

        rankCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().rank()));
        rankRollCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().rollNumber()));
        rankNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().studentName()));
        rankTotalCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().totalObtained()));
        rankPctCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().percentage()));
        rankGpaCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().gpa()));
    }

    private void loadLookups() {
        ServiceRegistry.getInstance().getAcademicService().listClassesForCurrentUser()
                .forEach(c -> classNames.put(c.getId(), c.getName()));

        allVisibleStudents = ServiceRegistry.getInstance().getStudentService().searchStudents(null, null, null, null);
        studentNames.clear();
        allVisibleStudents.forEach(s -> studentNames.put(s.getId(), s.getRollNumber() + " - " + s.getFullName()));

        List<Subject> subjects = ServiceRegistry.getInstance().getAcademicService().listSubjects();
        subjectNames.clear();
        subjects.forEach(s -> subjectNames.put(s.getId(), s.getCode() + " - " + s.getName()));

        subjectCombo.setItems(FXCollections.observableArrayList(subjects));
        subjectCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Subject s) { return s == null ? "" : s.getCode() + " - " + s.getName(); }
            @Override public Subject fromString(String s) { return null; }
        });
        if (!subjects.isEmpty()) {
            subjectCombo.setValue(subjects.get(0));
        }

        List<Exam> exams = ServiceRegistry.getInstance().getExamMarkService().listExamsForCurrentUser();
        examNames.clear();
        exams.forEach(e -> examNames.put(e.getId(), e.getName()));
        examCombo.setItems(FXCollections.observableArrayList(exams));
        examCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Exam e) {
                if (e == null) return "";
                String cls = classNames.getOrDefault(e.getClassId(), "");
                return (cls.isBlank() ? "" : cls + " — ") + e.getName() + " (" + e.getExamType() + ")";
            }
            @Override public Exam fromString(String s) { return null; }
        });
        if (!exams.isEmpty()) {
            examCombo.setValue(exams.get(0));
        }
    }

    private void refreshStudentListsForSelectedExam() {
        Exam selectedExam = examCombo.getValue();
        List<Student> classStudents = selectedExam != null && selectedExam.getClassId() != null
                ? allVisibleStudents.stream().filter(s -> selectedExam.getClassId().equals(s.getClassId())).toList()
                : allVisibleStudents;

        entryStudentCombo.setItems(FXCollections.observableArrayList(classStudents));
        entryStudentCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Student s) { return s == null ? "" : s.getRollNumber() + " - " + s.getFullName(); }
            @Override public Student fromString(String s) { return null; }
        });
        if (!classStudents.isEmpty()) {
            entryStudentCombo.setValue(classStudents.get(0));
        }

        if (studentFilterCombo != null) {
            List<Student> filterItems = new ArrayList<>();
            Student allStu = new Student();
            allStu.setFirstName("All Students");
            allStu.setLastName("");
            filterItems.add(allStu);
            filterItems.addAll(classStudents);
            studentFilterCombo.setItems(FXCollections.observableArrayList(filterItems));
            studentFilterCombo.setConverter(new StringConverter<>() {
                @Override public String toString(Student s) {
                    if (s == null) return "";
                    return s.getId() == null ? "All Students" : s.getRollNumber() + " - " + s.getFullName();
                }
                @Override public Student fromString(String s) { return null; }
            });
            studentFilterCombo.setValue(allStu);
        }
    }

    @FXML
    private void handleExamChanged() {
        refreshStudentListsForSelectedExam();
        loadData();
    }

    @FXML
    private void handleFilterChanged() {
        loadData();
    }

    @FXML
    private void handleCreateExam() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Create Exam");
        ButtonType saveBtn = new ButtonType("Create", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        TextField name = new TextField();
        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList("MIDTERM", "FINAL", "QUIZ", "ASSIGNMENT", "PRACTICAL"));
        type.setValue("MIDTERM");
        List<ClassSection> classes = ServiceRegistry.getInstance().getAcademicService().listClassesForCurrentUser();
        ComboBox<ClassSection> cls = new ComboBox<>(FXCollections.observableArrayList(classes));
        cls.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });
        if (!classes.isEmpty()) cls.setValue(classes.get(0));
        DatePicker date = new DatePicker(LocalDate.now());
        TextField maxMarks = new TextField("100");
        TextField passMarks = new TextField("40");

        g.addRow(0, new Label("Exam Name:"), name);
        g.addRow(1, new Label("Type:"), type);
        g.addRow(2, new Label("Class:"), cls);
        g.addRow(3, new Label("Date:"), date);
        g.addRow(4, new Label("Max Marks:"), maxMarks);
        g.addRow(5, new Label("Passing Marks:"), passMarks);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    Exam e = new Exam();
                    e.setName(name.getText());
                    e.setExamType(type.getValue());
                    e.setClassId(cls.getValue() != null ? cls.getValue().getId() : null);
                    e.setExamDate(date.getValue());
                    e.setMaxMarks(Double.parseDouble(maxMarks.getText().trim()));
                    e.setPassingMarks(Double.parseDouble(passMarks.getText().trim()));
                    ServiceRegistry.getInstance().getExamMarkService().createExam(e);
                    loadLookups();
                    refreshStudentListsForSelectedExam();
                    loadData();
                } catch (Exception ex) {
                    AlertUtil.showError("Create Exam Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleSaveMark() {
        Exam exam = examCombo.getValue();
        Subject subject = subjectCombo.getValue();
        Student student = entryStudentCombo.getValue();
        if (exam == null || subject == null || student == null) {
            AlertUtil.showWarning("Selection Required", "Select exam, subject, and student.");
            return;
        }
        try {
            double score = Double.parseDouble(entryScoreField.getText().trim());
            Mark saved = ServiceRegistry.getInstance().getExamMarkService()
                    .saveMark(exam.getId(), subject.getId(), student.getId(), score, entryRemarksField.getText());
            entryScoreField.clear();
            entryRemarksField.clear();
            studentGpaSummaryLabel.setText(String.format("Saved %s: %.1f/%.1f (%s)",
                    student.getRollNumber(), saved.getMarksObtained(), saved.getMaxMarks(), saved.getGrade()));
            loadData();
        } catch (NumberFormatException ex) {
            AlertUtil.showError("Invalid Score", "Marks must be a valid number.");
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Save Mark Failed", ex.getMessage());
        }
    }

    @FXML
    private void handleDownloadReportCard() {
        ServiceRegistry.getInstance().getStudentService().findByCurrentUser().ifPresent(student -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Save Report Card PDF");
            chooser.setInitialFileName("ReportCard_" + student.getRollNumber() + ".pdf");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf"));
            File file = chooser.showSaveDialog(NavigationManager.getInstance().getPrimaryStage());
            if (file == null) {
                return;
            }
            try {
                List<Mark> myMarks = ServiceRegistry.getInstance().getExamMarkService().getMarksForStudent(student.getId());
                List<List<String>> rows = new ArrayList<>();
                for (Mark m : myMarks) {
                    rows.add(List.of(
                            examNames.getOrDefault(m.getExamId(), "Exam"),
                            subjectNames.getOrDefault(m.getSubjectId(), "Subject"),
                            String.format("%.1f / %.1f", m.getMarksObtained(), m.getMaxMarks()),
                            String.format("%.1f%%", m.getPercentage()),
                            m.getGrade(),
                            String.valueOf(m.getGradePoint())
                    ));
                }
                double gpa = myMarks.stream().mapToDouble(Mark::getGradePoint).average().orElse(0.0);
                PdfReportUtil.writeTabularPdf(
                        file,
                        "Official Student Report Card",
                        "Student: " + student.getFullName() + " (" + student.getRollNumber() + ")  |  Cumulative GPA: " + String.format("%.2f", gpa),
                        List.of("Exam", "Subject", "Score", "Percentage", "Grade", "GPA"),
                        rows
                );
                AlertUtil.showInfo("Report Card Saved", "Report card exported to " + file.getAbsolutePath());
            } catch (Exception ex) {
                AlertUtil.showError("Export Failed", ex.getMessage());
            }
        });
    }

    private void loadData() {
        try {
            ExamMarkService service = ServiceRegistry.getInstance().getExamMarkService();
            if (SessionManager.getInstance().hasRole(Role.STUDENT)) {
                ServiceRegistry.getInstance().getStudentService().findByCurrentUser().ifPresent(st -> {
                    List<Mark> myMarks = service.getMarksForStudent(st.getId());
                    marksTable.setItems(FXCollections.observableArrayList(myMarks));
                    double gpa = myMarks.stream().mapToDouble(Mark::getGradePoint).average().orElse(0.0);
                    studentGpaSummaryLabel.setText(String.format("Cumulative GPA: %.2f  (%d subject records)", gpa, myMarks.size()));
                });
            } else if (examCombo.getValue() != null && subjectCombo.getValue() != null) {
                Student stuFilter = studentFilterCombo != null ? studentFilterCombo.getValue() : null;
                List<Mark> marks;
                if (stuFilter != null && stuFilter.getId() != null) {
                    marks = service.getMarksForStudent(stuFilter.getId()).stream()
                            .filter(m -> examCombo.getValue().getId().equals(m.getExamId()))
                            .toList();
                    studentGpaSummaryLabel.setText("Showing " + marks.size() + " subject mark(s) for " + stuFilter.getFullName());
                } else {
                    marks = service.getMarksForExamAndSubject(
                            examCombo.getValue().getId(), subjectCombo.getValue().getId());
                    studentGpaSummaryLabel.setText("Showing " + marks.size() + " mark entries for selected exam & subject.");
                }
                marksTable.setItems(FXCollections.observableArrayList(marks));
            }

            if (examCombo.getValue() != null) {
                rankTable.setItems(FXCollections.observableArrayList(
                        service.getClassRankList(examCombo.getValue().getId())));
            }
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Marks Failed", ex.getMessage());
        }
    }
}
