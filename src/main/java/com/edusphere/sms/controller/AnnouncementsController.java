package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Announcement;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.Role;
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
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller for targeted Announcements & Notices.
 */
public class AnnouncementsController {

    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    @FXML private HBox authorActionBar;
    @FXML private TableView<Announcement> announcementsTable;
    @FXML private TableColumn<Announcement, String> titleCol;
    @FXML private TableColumn<Announcement, String> priorityCol;
    @FXML private TableColumn<Announcement, String> targetCol;
    @FXML private TableColumn<Announcement, String> authorCol;
    @FXML private TableColumn<Announcement, String> dateCol;
    @FXML private TextArea detailContentArea;

    @FXML
    public void initialize() {
        boolean canPost = SessionManager.getInstance().hasRole(Role.ADMIN)
                || SessionManager.getInstance().hasRole(Role.TEACHER);
        if (authorActionBar != null) {
            authorActionBar.setVisible(canPost);
            authorActionBar.setManaged(canPost);
        }

        titleCol.setCellValueFactory(c -> new SimpleStringProperty(
                (c.getValue().isPinned() ? "[PINNED] " : "") + c.getValue().getTitle()));
        priorityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPriority()));
        targetCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTargetRole()));
        authorCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAuthorName()));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCreatedAt() != null ? TS_FMT.format(c.getValue().getCreatedAt()) : ""));

        announcementsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            if (detailContentArea != null) {
                detailContentArea.setText(n != null ? n.getContent() : "");
            }
        });

        loadAnnouncements();
    }

    @FXML
    private void handlePostAnnouncement() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Post Announcement");
        ButtonType postBtn = new ButtonType("Publish", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(postBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        TextField title = new TextField();
        TextArea content = new TextArea();
        content.setPrefRowCount(4);
        ComboBox<String> targetRole = new ComboBox<>(FXCollections.observableArrayList("ALL", "STUDENT", "TEACHER", "ADMIN"));
        targetRole.setValue("STUDENT");
        ComboBox<String> priority = new ComboBox<>(FXCollections.observableArrayList("NORMAL", "IMPORTANT", "URGENT"));
        priority.setValue("NORMAL");

        List<ClassSection> classChoices = new ArrayList<>();
        ClassSection anyClass = new ClassSection();
        anyClass.setName("All Classes");
        classChoices.add(anyClass);
        classChoices.addAll(ServiceRegistry.getInstance().getAcademicService().listClassesForCurrentUser());
        ComboBox<ClassSection> classCombo = new ComboBox<>(FXCollections.observableArrayList(classChoices));
        classCombo.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });
        classCombo.setValue(SessionManager.getInstance().hasRole(Role.TEACHER) && classChoices.size() > 1
                ? classChoices.get(1) : anyClass);

        List<Department> deptChoices = new ArrayList<>();
        Department anyDept = new Department();
        anyDept.setName("All Departments");
        deptChoices.add(anyDept);
        deptChoices.addAll(ServiceRegistry.getInstance().getAcademicService().listDepartments());
        ComboBox<Department> deptCombo = new ComboBox<>(FXCollections.observableArrayList(deptChoices));
        deptCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Department d) { return d == null ? "" : d.getName(); }
            @Override public Department fromString(String s) { return null; }
        });
        deptCombo.setValue(anyDept);

        CheckBox pinned = new CheckBox("Pin to top");

        g.addRow(0, new Label("Title:"), title);
        g.addRow(1, new Label("Target Role:"), targetRole);
        g.addRow(2, new Label("Target Class:"), classCombo);
        g.addRow(3, new Label("Target Dept:"), deptCombo);
        g.addRow(4, new Label("Priority:"), priority);
        g.addRow(5, new Label("Message:"), content);
        g.add(pinned, 1, 6);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == postBtn) {
                try {
                    Announcement a = new Announcement();
                    a.setTitle(title.getText());
                    a.setContent(content.getText());
                    a.setTargetRole(targetRole.getValue());
                    a.setTargetClassId(classCombo.getValue() != null ? classCombo.getValue().getId() : null);
                    a.setTargetDepartmentId(deptCombo.getValue() != null ? deptCombo.getValue().getId() : null);
                    a.setPriority(priority.getValue());
                    a.setPinned(pinned.isSelected());
                    ServiceRegistry.getInstance().getAnnouncementService().postAnnouncement(a);
                    loadAnnouncements();
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Publish Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleDeleteAnnouncement() {
        Announcement sel = announcementsTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select an announcement first.");
            return;
        }
        if (AlertUtil.confirm("Delete Announcement", "Delete '" + sel.getTitle() + "'?", "This cannot be undone.")) {
            try {
                ServiceRegistry.getInstance().getAnnouncementService().deleteAnnouncement(sel.getId());
                loadAnnouncements();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Failed", ex.getMessage());
            }
        }
    }

    private void loadAnnouncements() {
        try {
            List<Announcement> items = ServiceRegistry.getInstance()
                    .getAnnouncementService().listVisibleForCurrentUser();
            announcementsTable.setItems(FXCollections.observableArrayList(items));
            if (!items.isEmpty()) {
                announcementsTable.getSelectionModel().selectFirst();
            }
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Announcements Failed", ex.getMessage());
        }
    }
}
