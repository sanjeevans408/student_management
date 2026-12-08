package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;

/**
 * Controller for mandatory first-login or voluntary password updates.
 */
public class ChangePasswordController {

    @FXML private PasswordField currentPasswordField;
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label errorLabel;

    private Runnable onSuccess;

    public void setOnSuccess(Runnable onSuccess) {
        this.onSuccess = onSuccess;
    }

    @FXML
    public void initialize() {
        AlertUtil.clearInlineError(errorLabel);
    }

    @FXML
    private void handleSavePassword() {
        AlertUtil.clearInlineError(errorLabel);
        String current = currentPasswordField.getText();
        String next = newPasswordField.getText();
        String confirm = confirmPasswordField.getText();

        if (!next.equals(confirm)) {
            AlertUtil.showInlineError(errorLabel, "New password and confirmation do not match.");
            return;
        }
        try {
            ServiceRegistry.getInstance().getAuthService().changeOwnPassword(current, next);
            AlertUtil.showInfo("Password Updated", "Your password has been updated successfully.");
            if (onSuccess != null) {
                onSuccess.run();
            }
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showInlineError(errorLabel, ex.getMessage());
        }
    }
}
