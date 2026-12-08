package com.edusphere.sms.controller;

import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.service.ReportExportService;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.NavigationManager;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import org.bson.types.ObjectId;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller for exporting Student, Attendance, Marks, and Fee reports to PDF, Excel, or CSV.
 */
public class ReportsController {

    @FXML private ComboBox<ReportExportService.ReportType> reportTypeCombo;
    @FXML private ComboBox<ClassSection> classFilterCombo;
    @FXML private ComboBox<Exam> examFilterCombo;
    @FXML private Label statusLabel;

    @FXML
    public void initialize() {
        reportTypeCombo.setItems(FXCollections.observableArrayList(ReportExportService.ReportType.values()));
        reportTypeCombo.setValue(ReportExportService.ReportType.STUDENTS);

        List<ClassSection> classes = new ArrayList<>();
        ClassSection allClasses = new ClassSection();
        allClasses.setName("All Classes");
        classes.add(allClasses);
        classes.addAll(ServiceRegistry.getInstance().getAcademicService().listClassesForCurrentUser());
        classFilterCombo.setItems(FXCollections.observableArrayList(classes));
        classFilterCombo.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });
        classFilterCombo.setValue(allClasses);

        List<Exam> exams = ServiceRegistry.getInstance().getExamMarkService().listExamsForCurrentUser();
        examFilterCombo.setItems(FXCollections.observableArrayList(exams));
        examFilterCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Exam e) { return e == null ? "" : e.getName(); }
            @Override public Exam fromString(String s) { return null; }
        });
        if (!exams.isEmpty()) {
            examFilterCombo.setValue(exams.get(0));
        }
    }

    @FXML
    private void handleExportPdf() {
        export(ReportExportService.ExportFormat.PDF, "PDF Document", "*.pdf", ".pdf");
    }

    @FXML
    private void handleExportExcel() {
        export(ReportExportService.ExportFormat.EXCEL, "Excel Workbook", "*.xlsx", ".xlsx");
    }

    @FXML
    private void handleExportCsv() {
        export(ReportExportService.ExportFormat.CSV, "CSV File", "*.csv", ".csv");
    }

    private void export(ReportExportService.ExportFormat format, String desc, String extFilter, String ext) {
        ReportExportService.ReportType type = reportTypeCombo.getValue();
        FileChooser fc = new FileChooser();
        fc.setTitle("Export " + type.name() + " (" + format.name() + ")");
        fc.setInitialFileName(type.name().toLowerCase() + "_report" + ext);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(desc, extFilter));
        File file = fc.showSaveDialog(NavigationManager.getInstance().getPrimaryStage());
        if (file == null) {
            return;
        }
        try {
            ObjectId classId = classFilterCombo.getValue() != null ? classFilterCombo.getValue().getId() : null;
            ObjectId examId = examFilterCombo.getValue() != null ? examFilterCombo.getValue().getId() : null;
            ServiceRegistry.getInstance().getReportExportService()
                    .exportReport(type, format, file, classId, examId);
            if (statusLabel != null) {
                statusLabel.setText("Exported successfully to " + file.getAbsolutePath());
            }
            AlertUtil.showInfo("Export Complete", "Report saved to " + file.getAbsolutePath());
        } catch (Exception ex) {
            AlertUtil.showError("Export Failed", ex.getMessage());
        }
    }
}
