package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.NavigationManager;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;

/**
 * Profile screen supporting Student limited self-service updates (phone, address, photo)
 * and password change access for non-demo accounts.
 */
public class ProfileController {

    @FXML private Label nameLabel;
    @FXML private Label roleLabel;
    @FXML private Label usernameLabel;
    @FXML private Label emailLabel;
    @FXML private Label extraInfoLabel;
    @FXML private VBox studentEditBox;
    @FXML private TextField phoneField;
    @FXML private TextField addressField;
    @FXML private TextField photoPathField;
    @FXML private ImageView avatarImage;
    @FXML private Button changePasswordButton;
    @FXML private Label errorLabel;

    @FXML
    public void initialize() {
        AlertUtil.clearInlineError(errorLabel);
        User user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        nameLabel.setText(user.getFullName());
        roleLabel.setText(user.getRole().name() + (SessionManager.getInstance().isDemoSession() ? " (DEMO)" : ""));
        usernameLabel.setText(user.getUsername());
        emailLabel.setText(user.getEmail());

        if (changePasswordButton != null) {
            changePasswordButton.setDisable(user.isDemo());
        }

        boolean isStudent = user.getRole() == Role.STUDENT;
        studentEditBox.setVisible(isStudent);
        studentEditBox.setManaged(isStudent);

        if (isStudent) {
            ServiceRegistry.getInstance().getStudentService().findByCurrentUser().ifPresent(this::populateStudent);
        } else if (user.getRole() == Role.TEACHER) {
            ServiceRegistry.getInstance().getTeacherService().findByCurrentUser().ifPresent(this::populateTeacher);
        } else {
            extraInfoLabel.setText("Administrator Account");
        }
    }

    private void populateStudent(Student s) {
        extraInfoLabel.setText("Roll Number: " + s.getRollNumber()
                + (s.getGuardian() != null ? " | Guardian: " + s.getGuardian().getName() : ""));
        phoneField.setText(s.getPhone());
        addressField.setText(s.getAddress());
        photoPathField.setText(s.getPhotoPath());
        loadPhotoPreview(s.getPhotoPath());
    }

    private void populateTeacher(Teacher t) {
        extraInfoLabel.setText("Employee ID: " + t.getEmployeeId() + " | " + t.getQualification());
    }

    @FXML
    private void handleBrowsePhoto() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Select Profile Photo");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
        File file = fc.showOpenDialog(NavigationManager.getInstance().getPrimaryStage());
        if (file != null) {
            photoPathField.setText(file.getAbsolutePath());
            loadPhotoPreview(file.getAbsolutePath());
        }
    }

    @FXML
    private void handleSaveProfile() {
        AlertUtil.clearInlineError(errorLabel);
        try {
            ServiceRegistry.getInstance().getStudentService()
                    .updateOwnProfile(phoneField.getText(), addressField.getText(), photoPathField.getText());
            AlertUtil.showInfo("Profile Updated", "Your phone, address, and photo have been saved.");
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showInlineError(errorLabel, ex.getMessage());
        }
    }

    @FXML
    private void handleChangePassword() {
        NavigationManager.getInstance().showForcePasswordChangeModal(null);
    }

    private void loadPhotoPreview(String path) {
        if (avatarImage == null || path == null || path.isBlank()) {
            return;
        }
        File file = new File(path);
        if (file.exists()) {
            avatarImage.setImage(new Image(file.toURI().toString()));
        }
    }
}
