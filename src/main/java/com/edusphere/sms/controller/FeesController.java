package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Course;
import com.edusphere.sms.model.FeeStructure;
import com.edusphere.sms.model.Payment;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.service.FeeService;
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
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for Fee Structures, Student Dues, Payment Collection, and PDF Receipt Export.
 */
public class FeesController {

    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    @FXML private HBox adminBar;
    @FXML private TableView<FeeService.StudentFeeDue> duesTable;
    @FXML private TableColumn<FeeService.StudentFeeDue, String> dueRollCol;
    @FXML private TableColumn<FeeService.StudentFeeDue, String> dueNameCol;
    @FXML private TableColumn<FeeService.StudentFeeDue, Number> dueTotalCol;
    @FXML private TableColumn<FeeService.StudentFeeDue, Number> duePaidCol;
    @FXML private TableColumn<FeeService.StudentFeeDue, Number> duePendingCol;
    @FXML private TableColumn<FeeService.StudentFeeDue, String> dueStatusCol;

    @FXML private TableView<Payment> paymentsTable;
    @FXML private TableColumn<Payment, String> payReceiptCol;
    @FXML private TableColumn<Payment, String> payStudentCol;
    @FXML private TableColumn<Payment, Number> payAmountCol;
    @FXML private TableColumn<Payment, String> payMethodCol;
    @FXML private TableColumn<Payment, String> payStatusCol;
    @FXML private TableColumn<Payment, String> payDateCol;

    @FXML private TableView<FeeStructure> structuresTable;
    @FXML private TableColumn<FeeStructure, String> feeNameCol;
    @FXML private TableColumn<FeeStructure, String> feeCourseCol;
    @FXML private TableColumn<FeeStructure, Number> feeSemCol;
    @FXML private TableColumn<FeeStructure, Number> feeTotalCol;
    @FXML private TableColumn<FeeStructure, String> feeDueDateCol;

    private final Map<ObjectId, String> courseNames = new HashMap<>();
    private final Map<ObjectId, String> studentNames = new HashMap<>();

    @FXML
    public void initialize() {
        boolean isAdmin = SessionManager.getInstance().hasRole(Role.ADMIN);
        if (adminBar != null) {
            adminBar.setVisible(isAdmin);
            adminBar.setManaged(isAdmin);
        }

        setupColumns();
        loadData();
    }

    private void setupColumns() {
        dueRollCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().rollNumber()));
        dueNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().studentName()));
        dueTotalCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().totalFee()));
        duePaidCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().paidAmount()));
        duePendingCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().pendingAmount()));
        dueStatusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().status()));

        payReceiptCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReceiptNumber()));
        payStudentCol.setCellValueFactory(c -> new SimpleStringProperty(
                studentNames.getOrDefault(c.getValue().getStudentId(), "-")));
        payAmountCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getAmountPaid()));
        payMethodCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPaymentMethod()));
        payStatusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus()));
        payDateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getPaidAt() != null ? TS_FMT.format(c.getValue().getPaidAt()) : ""));

        feeNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        feeCourseCol.setCellValueFactory(c -> new SimpleStringProperty(
                courseNames.getOrDefault(c.getValue().getCourseId(), "-")));
        feeSemCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getSemester()));
        feeTotalCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getTotalAmount()));
        feeDueDateCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getDueDate())));
    }

    @FXML
    private void handleAddFeeStructure() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Create Fee Structure");
        ButtonType saveBtn = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(8);
        g.setPadding(new Insets(16));

        TextField name = new TextField();
        List<Course> courses = ServiceRegistry.getInstance().getAcademicService().listCourses();
        ComboBox<Course> courseCombo = new ComboBox<>(FXCollections.observableArrayList(courses));
        courseCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Course c) { return c == null ? "" : c.getName(); }
            @Override public Course fromString(String s) { return null; }
        });
        if (!courses.isEmpty()) courseCombo.setValue(courses.get(0));
        TextField sem = new TextField("1");
        TextField tuition = new TextField("2000");
        TextField lab = new TextField("250");
        TextField library = new TextField("100");
        TextField exam = new TextField("100");
        DatePicker dueDate = new DatePicker(LocalDate.now().plusDays(30));

        g.addRow(0, new Label("Fee Name:"), name);
        g.addRow(1, new Label("Course:"), courseCombo);
        g.addRow(2, new Label("Semester:"), sem);
        g.addRow(3, new Label("Tuition Fee:"), tuition);
        g.addRow(4, new Label("Lab Fee:"), lab);
        g.addRow(5, new Label("Library Fee:"), library);
        g.addRow(6, new Label("Exam Fee:"), exam);
        g.addRow(7, new Label("Due Date:"), dueDate);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    FeeStructure f = new FeeStructure();
                    f.setName(name.getText());
                    f.setCourseId(courseCombo.getValue() != null ? courseCombo.getValue().getId() : null);
                    f.setSemester(Integer.parseInt(sem.getText().trim()));
                    f.setTuitionFee(Double.parseDouble(tuition.getText().trim()));
                    f.setLabFee(Double.parseDouble(lab.getText().trim()));
                    f.setLibraryFee(Double.parseDouble(library.getText().trim()));
                    f.setExamFee(Double.parseDouble(exam.getText().trim()));
                    f.setDueDate(dueDate.getValue());
                    ServiceRegistry.getInstance().getFeeService().saveFeeStructure(f);
                    loadData();
                } catch (Exception ex) {
                    AlertUtil.showError("Save Fee Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleRecordPayment() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Record Fee Payment");
        ButtonType payBtn = new ButtonType("Record Payment", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(payBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        List<Student> students = ServiceRegistry.getInstance().getStudentService().searchStudents(null, null, null, null);
        ComboBox<Student> studentCombo = new ComboBox<>(FXCollections.observableArrayList(students));
        studentCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Student s) { return s == null ? "" : s.getRollNumber() + " - " + s.getFullName(); }
            @Override public Student fromString(String s) { return null; }
        });
        if (!students.isEmpty()) studentCombo.setValue(students.get(0));

        List<FeeStructure> fees = ServiceRegistry.getInstance().getFeeService().listFeeStructures();
        ComboBox<FeeStructure> feeCombo = new ComboBox<>(FXCollections.observableArrayList(fees));
        feeCombo.setConverter(new StringConverter<>() {
            @Override public String toString(FeeStructure f) { return f == null ? "" : f.getName() + " ($" + f.getTotalAmount() + ")"; }
            @Override public FeeStructure fromString(String s) { return null; }
        });
        if (!fees.isEmpty()) feeCombo.setValue(fees.get(0));

        TextField amount = new TextField("500");
        ComboBox<String> method = new ComboBox<>(FXCollections.observableArrayList("CARD", "CASH", "BANK_TRANSFER", "UPI", "ONLINE"));
        method.setValue("CARD");
        TextField remarks = new TextField();

        g.addRow(0, new Label("Student:"), studentCombo);
        g.addRow(1, new Label("Fee Structure:"), feeCombo);
        g.addRow(2, new Label("Amount ($):"), amount);
        g.addRow(3, new Label("Method:"), method);
        g.addRow(4, new Label("Remarks:"), remarks);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == payBtn) {
                try {
                    Payment p = ServiceRegistry.getInstance().getFeeService().recordPayment(
                            studentCombo.getValue().getId(),
                            feeCombo.getValue().getId(),
                            Double.parseDouble(amount.getText().trim()),
                            method.getValue(),
                            remarks.getText()
                    );
                    AlertUtil.showInfo("Payment Recorded", "Receipt generated: " + p.getReceiptNumber());
                    loadData();
                } catch (Exception ex) {
                    AlertUtil.showError("Payment Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleDownloadReceipt() {
        Payment selected = paymentsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.showWarning("Selection Required", "Select a payment row to export its receipt.");
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setInitialFileName(selected.getReceiptNumber() + ".pdf");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf"));
        File file = fc.showSaveDialog(NavigationManager.getInstance().getPrimaryStage());
        if (file == null) {
            return;
        }
        try {
            PdfReportUtil.writeTabularPdf(
                    file,
                    "Official Fee Payment Receipt",
                    "Receipt #: " + selected.getReceiptNumber() + "   |   Txn: " + selected.getTransactionRef(),
                    List.of("Field", "Value"),
                    List.of(
                            List.of("Student", studentNames.getOrDefault(selected.getStudentId(), selected.getStudentId().toHexString())),
                            List.of("Amount Paid", String.format("$%.2f", selected.getAmountPaid())),
                            List.of("Method", selected.getPaymentMethod()),
                            List.of("Status", selected.getStatus()),
                            List.of("Paid At", selected.getPaidAt() != null ? TS_FMT.format(selected.getPaidAt()) : ""),
                            List.of("Remarks", selected.getRemarks() != null ? selected.getRemarks() : "")
                    )
            );
            AlertUtil.showInfo("Receipt Exported", "Saved receipt to " + file.getAbsolutePath());
        } catch (Exception ex) {
            AlertUtil.showError("Export Failed", ex.getMessage());
        }
    }

    private void loadData() {
        try {
            ServiceRegistry.getInstance().getAcademicService().listCourses()
                    .forEach(c -> courseNames.put(c.getId(), c.getName()));
            ServiceRegistry.getInstance().getStudentService().searchStudents(null, null, null, null)
                    .forEach(s -> studentNames.put(s.getId(), s.getRollNumber() + " - " + s.getFullName()));

            FeeService fs = ServiceRegistry.getInstance().getFeeService();
            duesTable.setItems(FXCollections.observableArrayList(fs.calculateDuesForCurrentUser()));
            paymentsTable.setItems(FXCollections.observableArrayList(fs.listPaymentsForCurrentUser()));
            structuresTable.setItems(FXCollections.observableArrayList(fs.listFeeStructures()));
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Fee Data Error", ex.getMessage());
        }
    }
}
