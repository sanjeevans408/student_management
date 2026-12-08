package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.AuditLog;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Pagination;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Admin controller for inspecting system and demo audit logs.
 */
public class AuditLogsController {

    private static final int PAGE_SIZE = 20;
    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    @FXML private TextField searchField;
    @FXML private ComboBox<String> moduleFilterCombo;
    @FXML private CheckBox demoOnlyCheck;
    @FXML private TableView<AuditLog> logsTable;
    @FXML private TableColumn<AuditLog, String> timestampCol;
    @FXML private TableColumn<AuditLog, String> usernameCol;
    @FXML private TableColumn<AuditLog, String> roleCol;
    @FXML private TableColumn<AuditLog, String> moduleCol;
    @FXML private TableColumn<AuditLog, String> actionCol;
    @FXML private TableColumn<AuditLog, String> detailsCol;
    @FXML private Pagination pagination;

    private List<AuditLog> records = new ArrayList<>();

    @FXML
    public void initialize() {
        moduleFilterCombo.setItems(FXCollections.observableArrayList(
                "ALL", "AUTH", "USERS", "STUDENTS", "TEACHERS", "ACADEMICS",
                "ATTENDANCE", "EXAMS", "TIMETABLE", "FEES", "ANNOUNCEMENTS", "SETTINGS", "SYSTEM"
        ));
        moduleFilterCombo.setValue("ALL");

        timestampCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getTimestamp() != null ? TS_FMT.format(c.getValue().getTimestamp()) : ""));
        usernameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getUsername()));
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRole()));
        moduleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getModule()));
        actionCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAction()));
        detailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDetails()));

        pagination.currentPageIndexProperty().addListener((obs, oldV, newV) -> renderPage(newV.intValue()));
        loadLogs();
    }

    @FXML
    private void handleFilter() {
        loadLogs();
    }

    private void loadLogs() {
        try {
            Boolean demoFilter = demoOnlyCheck.isSelected() ? Boolean.TRUE : null;
            records = ServiceRegistry.getInstance().getAuditLogService()
                    .searchLogs(searchField.getText(), moduleFilterCombo.getValue(), demoFilter, 500);
            int pages = Math.max(1, (int) Math.ceil((double) records.size() / PAGE_SIZE));
            pagination.setPageCount(pages);
            pagination.setCurrentPageIndex(0);
            renderPage(0);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Audit Log Error", ex.getMessage());
        }
    }

    private void renderPage(int pageIndex) {
        int from = pageIndex * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, records.size());
        if (from >= records.size()) {
            logsTable.setItems(FXCollections.observableArrayList());
        } else {
            logsTable.setItems(FXCollections.observableArrayList(records.subList(from, to)));
        }
    }
}
