package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.LearnVideo;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.NavigationManager;
import javafx.beans.property.SimpleIntegerProperty;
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
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import org.bson.types.ObjectId;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for Learn Videos: Teachers/Admins publish subject/class video lessons
 * and Students browse and launch them.
 */
public class LearnVideosController {

    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault());

    @FXML private TextField searchField;
    @FXML private ComboBox<Subject> subjectFilterCombo;
    @FXML private HBox authorActionBar;
    @FXML private TableView<LearnVideo> videosTable;
    @FXML private TableColumn<LearnVideo, String> titleCol;
    @FXML private TableColumn<LearnVideo, String> subjectCol;
    @FXML private TableColumn<LearnVideo, String> classCol;
    @FXML private TableColumn<LearnVideo, String> teacherCol;
    @FXML private TableColumn<LearnVideo, Number> durationCol;
    @FXML private TableColumn<LearnVideo, String> dateCol;
    @FXML private TextArea descriptionArea;
    @FXML private Label videoUrlLabel;

    private final Map<ObjectId, String> subjectNames = new HashMap<>();
    private final Map<ObjectId, String> classNames = new HashMap<>();

    @FXML
    public void initialize() {
        boolean canManage = SessionManager.getInstance().hasRole(Role.ADMIN)
                || SessionManager.getInstance().hasRole(Role.TEACHER);
        if (authorActionBar != null) {
            authorActionBar.setVisible(canManage);
            authorActionBar.setManaged(canManage);
        }

        titleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));
        subjectCol.setCellValueFactory(c -> new SimpleStringProperty(
                subjectNames.getOrDefault(c.getValue().getSubjectId(), "-")));
        classCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getClassId() != null
                        ? classNames.getOrDefault(c.getValue().getClassId(), "-")
                        : "All Classes"));
        teacherCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTeacherName()));
        durationCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getDurationMinutes()));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCreatedAt() != null ? TS_FMT.format(c.getValue().getCreatedAt()) : ""));

        videosTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            descriptionArea.setText(n != null ? n.getDescription() : "");
            videoUrlLabel.setText(n != null ? n.getVideoUrl() : "");
        });

        loadLookups();
        loadVideos();
    }

    @FXML
    private void handleSearch() {
        loadVideos();
    }

    @FXML
    private void handleWatchVideo() {
        LearnVideo sel = videosTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a learning video first.");
            return;
        }
        String location = sel.getVideoUrl();
        if (location == null || location.isBlank()) {
            AlertUtil.showError("Unavailable", "No video URL or file path is attached.");
            return;
        }
        try {
            if (!Desktop.isDesktopSupported()) {
                AlertUtil.showInfo("Video Link", "Open this video in your player or browser:\n" + location);
                return;
            }
            Desktop desktop = Desktop.getDesktop();
            if (location.startsWith("http://") || location.startsWith("https://")) {
                desktop.browse(new URI(location));
            } else {
                File f = new File(location);
                if (!f.exists()) {
                    AlertUtil.showError("File Not Found", "Local video file does not exist:\n" + location);
                    return;
                }
                desktop.open(f);
            }
        } catch (Exception ex) {
            AlertUtil.showError("Unable to Open Video",
                    "Could not launch video automatically (" + ex.getMessage() + ").\nLink: " + location);
        }
    }

    @FXML
    private void handleAddVideo() {
        openVideoDialog(null);
    }

    @FXML
    private void handleEditVideo() {
        LearnVideo sel = videosTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a video to edit.");
            return;
        }
        openVideoDialog(sel);
    }

    @FXML
    private void handleDeleteVideo() {
        LearnVideo sel = videosTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertUtil.showWarning("Selection Required", "Select a video to delete.");
            return;
        }
        if (AlertUtil.confirm("Delete Video", "Delete '" + sel.getTitle() + "'?", "This cannot be undone.")) {
            try {
                ServiceRegistry.getInstance().getLearnVideoService().deleteVideo(sel.getId());
                loadVideos();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Delete Failed", ex.getMessage());
            }
        }
    }

    private void openVideoDialog(LearnVideo existing) {
        boolean isNew = existing == null;
        LearnVideo target = isNew ? new LearnVideo() : existing;

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(isNew ? "Add Learn Video" : "Edit Learn Video");
        ButtonType saveBtn = new ButtonType("Save Video", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        TextField title = new TextField(target.getTitle());
        TextField urlField = new TextField(target.getVideoUrl());
        urlField.setPromptText("https://... or local MP4 path");
        javafx.scene.control.Button browseBtn = new javafx.scene.control.Button("Browse File...");
        browseBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Select Video File");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Video Files", "*.mp4", "*.mkv", "*.mov", "*.webm"));
            File f = fc.showOpenDialog(NavigationManager.getInstance().getPrimaryStage());
            if (f != null) {
                urlField.setText(f.getAbsolutePath());
            }
        });

        List<Subject> subjects = ServiceRegistry.getInstance().getAcademicService().listSubjects();
        ComboBox<Subject> subjCombo = new ComboBox<>(FXCollections.observableArrayList(subjects));
        subjCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Subject s) { return s == null ? "" : s.getCode() + " - " + s.getName(); }
            @Override public Subject fromString(String s) { return null; }
        });
        if (target.getSubjectId() != null) {
            subjects.stream().filter(s -> s.getId().equals(target.getSubjectId())).findFirst().ifPresent(subjCombo::setValue);
        } else if (!subjects.isEmpty()) {
            subjCombo.setValue(subjects.get(0));
        }

        List<ClassSection> classChoices = new ArrayList<>();
        if (SessionManager.getInstance().hasRole(Role.ADMIN)) {
            ClassSection all = new ClassSection();
            all.setName("All Classes");
            classChoices.add(all);
        }
        classChoices.addAll(ServiceRegistry.getInstance().getAcademicService().listClassesForCurrentUser());
        ComboBox<ClassSection> classCombo = new ComboBox<>(FXCollections.observableArrayList(classChoices));
        classCombo.setConverter(new StringConverter<>() {
            @Override public String toString(ClassSection c) { return c == null ? "" : c.getName(); }
            @Override public ClassSection fromString(String s) { return null; }
        });
        if (target.getClassId() != null) {
            classChoices.stream().filter(c -> target.getClassId().equals(c.getId())).findFirst().ifPresent(classCombo::setValue);
        } else if (!classChoices.isEmpty()) {
            classCombo.setValue(classChoices.get(0));
        }

        TextField duration = new TextField(target.getDurationMinutes() > 0 ? String.valueOf(target.getDurationMinutes()) : "20");
        TextArea desc = new TextArea(target.getDescription());
        desc.setPrefRowCount(3);

        g.addRow(0, new Label("Title:"), title);
        g.addRow(1, new Label("Subject:"), subjCombo);
        g.addRow(2, new Label("Class / Cohort:"), classCombo);
        g.addRow(3, new Label("Video URL / File:"), new HBox(6, urlField, browseBtn));
        g.addRow(4, new Label("Duration (mins):"), duration);
        g.addRow(5, new Label("Description:"), desc);
        dialog.getDialogPane().setContent(g);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == saveBtn) {
                try {
                    target.setTitle(title.getText());
                    target.setSubjectId(subjCombo.getValue() != null ? subjCombo.getValue().getId() : null);
                    target.setClassId(classCombo.getValue() != null ? classCombo.getValue().getId() : null);
                    target.setVideoUrl(urlField.getText());
                    target.setDurationMinutes(Integer.parseInt(duration.getText().trim()));
                    target.setDescription(desc.getText());
                    ServiceRegistry.getInstance().getLearnVideoService().saveVideo(target);
                    loadVideos();
                } catch (NumberFormatException ex) {
                    AlertUtil.showError("Validation Error", "Duration must be a whole number of minutes.");
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Save Video Failed", ex.getMessage());
                }
            }
        });
    }

    private void loadLookups() {
        List<Subject> subjects = ServiceRegistry.getInstance().getAcademicService().listSubjects();
        subjectNames.clear();
        subjects.forEach(s -> subjectNames.put(s.getId(), s.getCode() + " - " + s.getName()));

        ServiceRegistry.getInstance().getAcademicService().listClasses()
                .forEach(c -> classNames.put(c.getId(), c.getName()));

        List<Subject> filterItems = new ArrayList<>();
        Subject all = new Subject();
        all.setName("All Subjects");
        filterItems.add(all);
        filterItems.addAll(subjects);
        subjectFilterCombo.setItems(FXCollections.observableArrayList(filterItems));
        subjectFilterCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Subject s) {
                if (s == null) return "";
                return s.getId() == null ? s.getName() : s.getCode() + " - " + s.getName();
            }
            @Override public Subject fromString(String s) { return null; }
        });
        subjectFilterCombo.setValue(all);
    }

    private void loadVideos() {
        try {
            Subject sel = subjectFilterCombo.getValue();
            ObjectId subjId = (sel != null && sel.getId() != null) ? sel.getId() : null;
            List<LearnVideo> items = ServiceRegistry.getInstance().getLearnVideoService()
                    .listVisibleForCurrentUser(subjId, searchField.getText());
            videosTable.setItems(FXCollections.observableArrayList(items));
            if (!items.isEmpty()) {
                videosTable.getSelectionModel().selectFirst();
            }
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Videos Failed", ex.getMessage());
        }
    }
}
