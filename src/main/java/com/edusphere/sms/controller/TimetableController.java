package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.TimetableEntry;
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
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for weekly class schedules and timetable conflict detection.
 */
public class TimetableController {

    @FXML private ComboBox<ClassSection> classFilterCombo;
    @FXML private HBox adminBar;
    @FXML private TableView<TimetableEntry> timetableTable;
    @FXML private TableColumn<TimetableEntry, String> dayCol;
    @FXML private TableColumn<TimetableEntry, String> timeCol;
    @FXML private TableColumn<TimetableEntry, String> classCol;
    @FXML private TableColumn<TimetableEntry, String> subjectCol;
    @FXML private TableColumn<TimetableEntry, String> teacherCol;
    @FXML private TableColumn<TimetableEntry, String> roomCol;

    private final Map<ObjectId, String> classNames = new HashMap<>();
    private final Map<ObjectId, String> subjectNames = new HashMap<>();
    private final Map<ObjectId, String> teacherNames = new HashMap<>();

    @FXML
    public void initialize() {
        boolean isAdmin = SessionManager.getInstance().hasRole(Role.ADMIN);
        if (adminBar != null) {
            adminBar.setVisible(isAdmin);
            adminBar.setManaged(isAdmin);
        }

        dayCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDayOfWeek()));
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStartTime() + " - " + c.getValue().getEndTime()));
        classCol.setCellValueFactory(c -> new SimpleStringProperty(classNames.getOrDefault(c.getValue().getClassId(), "-")));
        subjectCol.setCellValueFactory(c -> new SimpleStringProperty(subjectNames.getOrDefault(c.getValue().getSubjectId(), "-")));
        teacherCol.setCellValueFactory(c -> new SimpleStringProperty(teacherNames.getOrDefault(c.getValue().getTeacherId(), "-")));
        roomCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRoom()));

        loadLookups();
        loadTimetable();
    }

    @FXML
    private void handleFilterChanged() {
        loadTimetable();
    }

    @FXML
    private void handleAddSlot() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Timetable Slot");
        dialog.setHeaderText("Conflicts with class, teacher, or room schedules are automatically blocked.");
        ButtonType saveBtn = new ButtonType("Save Slot", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        List<ClassSection> classes = ServiceRegistry.getInstance().getAcademicService().listClasses();
        ComboBox<ClassSection> cls = new ComboBox<>(FXCollections.observableArrayList(classes));
        cls.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });

        List<Subject> subjects = ServiceRegistry.getInstance().getAcademicService().listSubjects();
        ComboBox<Subject> subj = new ComboBox<>(FXCollections.observableArrayList(subjects));
        subj.setConverter(new StringConverter<>() {
            @Override public String toString(Subject s) { return s == null ? "" : s.getCode() + " - " + s.getName(); }
            @Override public Subject fromString(String s) { return null; }
        });

        List<Teacher> teachers = ServiceRegistry.getInstance().getTeacherService().searchTeachers(null, null);
        ComboBox<Teacher> tch = new ComboBox<>(FXCollections.observableArrayList(teachers));
        tch.setConverter(new StringConverter<>() {
            @Override public String toString(Teacher t) { return t == null ? "" : t.getFullName(); }
            @Override public Teacher fromString(String s) { return null; }
        });

        ComboBox<String> day = new ComboBox<>(FXCollections.observableArrayList(
                "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"));
        day.setValue("MONDAY");
        TextField start = new TextField("09:00");
        TextField end = new TextField("10:00");
        TextField room = new TextField("Room 301");

        g.addRow(0, new Label("Class:"), cls);
        g.addRow(1, new Label("Subject:"), subj);
        g.addRow(2, new Label("Teacher:"), tch);
        g.addRow(3, new Label("Day:"), day);
        g.addRow(4, new Label("Start (HH:mm):"), start);
        g.addRow(5, new Label("End (HH:mm):"), end);
        g.addRow(6, new Label("Room:"), room);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    TimetableEntry entry = new TimetableEntry();
                    entry.setClassId(cls.getValue() != null ? cls.getValue().getId() : null);
                    entry.setSubjectId(subj.getValue() != null ? subj.getValue().getId() : null);
                    entry.setTeacherId(tch.getValue() != null ? tch.getValue().getId() : null);
                    entry.setDayOfWeek(day.getValue());
                    entry.setStartTime(start.getText());
                    entry.setEndTime(end.getText());
                    entry.setRoom(room.getText());
                    ServiceRegistry.getInstance().getTimetableService().addSlot(entry);
                    loadTimetable();
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Schedule Conflict / Validation", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleDeleteSlot() {
        TimetableEntry sel = timetableTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a timetable slot first.");
            return;
        }
        if (AlertUtil.confirm("Delete Slot", "Remove this scheduled slot?", "This cannot be undone.")) {
            try {
                ServiceRegistry.getInstance().getTimetableService().deleteSlot(sel.getId());
                loadTimetable();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Failed", ex.getMessage());
            }
        }
    }

    private void loadLookups() {
        List<ClassSection> classes = ServiceRegistry.getInstance().getAcademicService().listClasses();
        classes.forEach(c -> classNames.put(c.getId(), c.getName()));
        ServiceRegistry.getInstance().getAcademicService().listSubjects()
                .forEach(s -> subjectNames.put(s.getId(), s.getCode() + " - " + s.getName()));
        ServiceRegistry.getInstance().getTeacherService().searchTeachers(null, null)
                .forEach(t -> teacherNames.put(t.getId(), t.getFullName()));

        List<ClassSection> filterItems = new ArrayList<>();
        ClassSection all = new ClassSection();
        all.setName("All Classes");
        filterItems.add(all);
        filterItems.addAll(classes);
        classFilterCombo.setItems(FXCollections.observableArrayList(filterItems));
        classFilterCombo.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });
        classFilterCombo.setValue(all);
    }

    private void loadTimetable() {
        try {
            ClassSection sel = classFilterCombo.getValue();
            ObjectId classId = (sel != null && sel.getId() != null) ? sel.getId() : null;
            List<TimetableEntry> slots = ServiceRegistry.getInstance()
                    .getTimetableService().listForCurrentUser(classId);
            timetableTable.setItems(FXCollections.observableArrayList(slots));
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Timetable Failed", ex.getMessage());
        }
    }
}
