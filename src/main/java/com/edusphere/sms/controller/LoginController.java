package com.edusphere.sms.controller;

import com.edusphere.sms.config.AppConfig;
import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.service.AuthService;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import com.edusphere.sms.util.NavigationManager;
import com.edusphere.sms.util.ThemeManager;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * Controller for the login screen, including standard authentication,
 * forgot-password reset, database connectivity retry banner, and one-click Try Demo panel.
 */
public class LoginController {

    private static final Logger LOG = LoggerFactory.getLogger(LoginController.class);

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private HBox dbErrorBanner;
    @FXML private Label dbErrorLabel;
    @FXML private VBox tryDemoPanel;
    @FXML private Button themeToggleButton;

    @FXML
    public void initialize() {
        AlertUtil.clearInlineError(errorLabel);
        updateDbBanner();
        boolean demoEnabled = AppConfig.getInstance().isDemoEnabled();
        if (tryDemoPanel != null) {
            tryDemoPanel.setVisible(demoEnabled);
            tryDemoPanel.setManaged(demoEnabled);
        }
        updateThemeButtonText();
    }

    @FXML
    private void handleLogin() {
        AlertUtil.clearInlineError(errorLabel);
        String typedUser = usernameField.getText() != null ? usernameField.getText().trim() : "";
        boolean isDemoUsername = "demo.admin".equals(typedUser)
                || "demo.teacher".equals(typedUser)
                || "demo.student".equals(typedUser);

        if (isDemoUsername && AppConfig.getInstance().isDemoEnabled()) {
            if (!ensureDemoReady()) {
                return;
            }
        } else if (!ensureConnected()) {
            return;
        }

        try {
            AuthService authService = ServiceRegistry.getInstance().getAuthService();
            User user = authService.login(usernameField.getText(), passwordField.getText());
            proceedAfterLogin(user);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showInlineError(errorLabel, ex.getMessage());
        }
    }

    @FXML
    private void handleDemoAdmin() {
        runDemoLogin("demo.admin", "Admin@123", Role.ADMIN);
    }

    @FXML
    private void handleDemoTeacher() {
        runDemoLogin("demo.teacher", "Teacher@123", Role.TEACHER);
    }

    @FXML
    private void handleDemoStudent() {
        runDemoLogin("demo.student", "Student@123", Role.STUDENT);
    }

    @FXML
    private void handleRetryDatabase() {
        try {
            ServiceRegistry.getInstance().initialize();
            updateDbBanner();
            AlertUtil.clearInlineError(errorLabel);
        } catch (DatabaseException ex) {
            updateDbBanner();
            AlertUtil.showInlineError(errorLabel, "Unable to reach database: " + ex.getMessage());
        }
    }

    @FXML
    private void handleForgotPassword() {
        if (!ensureConnected()) {
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reset Password");
        dialog.setHeaderText("Verify your username and registered email to receive a temporary password.");

        ButtonType resetBtn = new ButtonType("Reset Password", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(resetBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField userInput = new TextField();
        userInput.setPromptText("Username");
        TextField emailInput = new TextField();
        emailInput.setPromptText("Registered email");
        grid.add(new Label("Username:"), 0, 0);
        grid.add(userInput, 1, 0);
        grid.add(new Label("Email:"), 0, 1);
        grid.add(emailInput, 1, 1);
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == resetBtn) {
            try {
                String tempPass = ServiceRegistry.getInstance().getAuthService()
                        .requestPasswordReset(userInput.getText(), emailInput.getText());
                AlertUtil.showInfo("Temporary Password Issued",
                        "Your temporary password is: " + tempPass
                        + "\nPlease sign in and set a new password immediately.");
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Password Reset Failed", ex.getMessage());
            }
        }
    }

    @FXML
    private void handleToggleTheme() {
        if (usernameField.getScene() != null) {
            ThemeManager.getInstance().toggle(usernameField.getScene());
            updateThemeButtonText();
        }
    }

    private void runDemoLogin(String demoUsername, String demoPassword, Role role) {
        AlertUtil.clearInlineError(errorLabel);
        usernameField.setText(demoUsername);
        passwordField.setText(demoPassword);
        if (!ensureDemoReady()) {
            return;
        }
        try {
            User user = ServiceRegistry.getInstance().getAuthService().loginDemoRole(role);
            proceedAfterLogin(user);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showInlineError(errorLabel, ex.getMessage());
        }
    }

    private void proceedAfterLogin(User user) {
        if (user.isMustChangePassword() && !user.isDemo()) {
            NavigationManager.getInstance().showForcePasswordChangeModal(
                    () -> NavigationManager.getInstance().showMainLayout());
        } else {
            NavigationManager.getInstance().showMainLayout();
        }
    }

    private boolean ensureDemoReady() {
        if (!AppConfig.getInstance().isDemoEnabled()) {
            AlertUtil.showInlineError(errorLabel, "Demo mode is disabled in configuration.");
            return false;
        }
        if (ServiceRegistry.getInstance().isAtlasConnected()
                || ServiceRegistry.getInstance().isOfflineDemoMode()) {
            return true;
        }
        String uri = AppConfig.getInstance().getMongoUri();
        if (uri != null && !uri.isBlank() && !uri.contains("<username>") && !uri.contains("<password>")) {
            try {
                ServiceRegistry.getInstance().initialize();
                updateDbBanner();
                return true;
            } catch (DatabaseException ex) {
                LOG.warn("Atlas unreachable for Try Demo, falling back to offline demo sandbox: {}", ex.getMessage());
            }
        }
        ServiceRegistry.getInstance().initializeOfflineDemo();
        return true;
    }

    private boolean ensureConnected() {
        if (ServiceRegistry.getInstance().isAtlasConnected()) {
            return true;
        }
        try {
            ServiceRegistry.getInstance().initialize();
            updateDbBanner();
            return true;
        } catch (DatabaseException ex) {
            updateDbBanner();
            AlertUtil.showInlineError(errorLabel,
                    "Unable to reach database. Configure config.properties / MONGO_URI, or use Try Demo.");
            return false;
        }
    }

    private void updateDbBanner() {
        boolean disconnected = !ServiceRegistry.getInstance().isAtlasConnected();
        if (dbErrorBanner != null) {
            dbErrorBanner.setVisible(disconnected);
            dbErrorBanner.setManaged(disconnected);
        }
        if (dbErrorLabel != null && disconnected) {
            dbErrorLabel.setText(
                    "Unable to reach database — set config.properties or MONGO_URI for live Atlas, or use Try Demo below.");
        }
    }

    private void updateThemeButtonText() {
        if (themeToggleButton != null) {
            themeToggleButton.setText(ThemeManager.getInstance().isDarkMode() ? "Light Mode" : "Dark Mode");
        }
    }
}
