package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.GradingRule;
import com.edusphere.sms.model.SystemSetting;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.util.ArrayList;

/**
 * Admin controller for viewing and configuring institution name, attendance threshold,
 * lockout limit, and grading scale rules.
 */
public class SettingsController {

    @FXML private TextField institutionField;
    @FXML private TextField attendanceThresholdField;
    @FXML private TextField maxAttemptsField;
    @FXML private TableView<GradingRule> gradingTable;
    @FXML private TableColumn<GradingRule, String> gradeCol;
    @FXML private TableColumn<GradingRule, Number> minPctCol;
    @FXML private TableColumn<GradingRule, Number> maxPctCol;
    @FXML private TableColumn<GradingRule, Number> gpCol;
    @FXML private TextField gradeInput;
    @FXML private TextField minPctInput;
    @FXML private TextField maxPctInput;
    @FXML private TextField gpInput;
    @FXML private Button saveSettingsButton;
    @FXML private Label errorLabel;
    @FXML private Label demoNoticeLabel;

    private final ObservableList<GradingRule> rules = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        AlertUtil.clearInlineError(errorLabel);
        gradeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getGrade()));
        minPctCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getMinPercentage()));
        maxPctCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getMaxPercentage()));
        gpCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getGradePoint()));
        gradingTable.setItems(rules);

        boolean isDemo = SessionManager.getInstance().isDemoSession();
        if (demoNoticeLabel != null) {
            demoNoticeLabel.setVisible(isDemo);
            demoNoticeLabel.setManaged(isDemo);
        }
        if (saveSettingsButton != null) {
            saveSettingsButton.setDisable(isDemo);
        }

        loadSettings();
    }

    @FXML
    private void handleAddGradeRule() {
        AlertUtil.clearInlineError(errorLabel);
        try {
            String grade = gradeInput.getText().trim();
            double min = Double.parseDouble(minPctInput.getText().trim());
            double max = Double.parseDouble(maxPctInput.getText().trim());
            double gp = Double.parseDouble(gpInput.getText().trim());
            rules.add(new GradingRule(grade, min, max, gp));
            gradeInput.clear();
            minPctInput.clear();
            maxPctInput.clear();
            gpInput.clear();
        } catch (NumberFormatException ex) {
            AlertUtil.showInlineError(errorLabel, "Min %, Max %, and Grade Point must be valid numbers.");
        }
    }

    @FXML
    private void handleRemoveGradeRule() {
        GradingRule selected = gradingTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            rules.remove(selected);
        }
    }

    @FXML
    private void handleSaveSettings() {
        AlertUtil.clearInlineError(errorLabel);
        try {
            SystemSetting updated = new SystemSetting();
            updated.setInstitutionName(institutionField.getText());
            updated.setAttendanceThresholdPercent(Double.parseDouble(attendanceThresholdField.getText().trim()));
            updated.setMaxLoginAttempts(Integer.parseInt(maxAttemptsField.getText().trim()));
            updated.setGradingScale(new ArrayList<>(rules));

            ServiceRegistry.getInstance().getSettingsService().updateSettings(updated);
            AlertUtil.showInfo("Settings Saved", "System configuration updated successfully.");
        } catch (NumberFormatException ex) {
            AlertUtil.showInlineError(errorLabel, "Attendance threshold and max login attempts must be numeric.");
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showInlineError(errorLabel, ex.getMessage());
        }
    }

    private void loadSettings() {
        try {
            SystemSetting s = ServiceRegistry.getInstance().getSettingsService().getSettings();
            institutionField.setText(s.getInstitutionName());
            attendanceThresholdField.setText(String.valueOf(s.getAttendanceThresholdPercent()));
            maxAttemptsField.setText(String.valueOf(s.getMaxLoginAttempts()));
            rules.setAll(s.getGradingScale());
        } catch (DatabaseException ex) {
            AlertUtil.showInlineError(errorLabel, ex.getMessage());
        }
    }
}
