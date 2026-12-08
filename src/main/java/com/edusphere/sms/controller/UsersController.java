package com.edusphere.sms.controller;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.service.SessionManager;
import com.edusphere.sms.service.UserService;
import com.edusphere.sms.service.exception.AppException;
import com.edusphere.sms.util.AlertUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Pagination;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Admin controller for user account lifecycle: creation, activation/deactivation,
 * unlocking, password resets, deletion, and real-admin demo data reset.
 */
public class UsersController {

    private static final int PAGE_SIZE = 15;
    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    @FXML private TextField searchField;
    @FXML private ComboBox<String> roleFilterCombo;
    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, String> usernameCol;
    @FXML private TableColumn<User, String> fullNameCol;
    @FXML private TableColumn<User, String> emailCol;
    @FXML private TableColumn<User, String> roleCol;
    @FXML private TableColumn<User, String> statusCol;
    @FXML private TableColumn<User, String> lastLoginCol;
    @FXML private Pagination pagination;
    @FXML private Button resetDemoDataButton;
    @FXML private Label statusMessageLabel;

    private List<User> filteredUsers = new ArrayList<>();

    @FXML
    public void initialize() {
        roleFilterCombo.setItems(FXCollections.observableArrayList("ALL", "ADMIN", "TEACHER", "STUDENT"));
        roleFilterCombo.setValue("ALL");

        usernameCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getUsername() + (c.getValue().isDemo() ? " [DEMO]" : "")));
        fullNameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getRole() != null ? c.getValue().getRole().name() : ""));
        statusCol.setCellValueFactory(c -> {
            User u = c.getValue();
            if (u.isLocked()) {
                return new SimpleStringProperty("LOCKED");
            }
            return new SimpleStringProperty(u.isActive() ? "ACTIVE" : "INACTIVE");
        });
        lastLoginCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getLastLoginAt() != null ? TS_FMT.format(c.getValue().getLastLoginAt()) : "Never"));

        boolean isRealAdmin = SessionManager.getInstance().isRealAdmin();
        if (resetDemoDataButton != null) {
            resetDemoDataButton.setVisible(isRealAdmin);
            resetDemoDataButton.setManaged(isRealAdmin);
        }

        pagination.currentPageIndexProperty().addListener((obs, oldV, newV) -> renderPage(newV.intValue()));
        loadUsers();
    }

    @FXML
    private void handleSearch() {
        loadUsers();
    }

    @FXML
    private void handleCreateUser() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Create User Account");
        dialog.setHeaderText("Add a new Admin, Teacher, or Student login account.");
        ButtonType saveBtn = new ButtonType("Create", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField usernameInput = new TextField();
        TextField fullNameInput = new TextField();
        TextField emailInput = new TextField();
        PasswordField passwordInput = new PasswordField();
        ComboBox<Role> roleCombo = new ComboBox<>(FXCollections.observableArrayList(Role.values()));
        roleCombo.setValue(Role.STUDENT);
        CheckBox forceChange = new CheckBox("Require password change on first login");
        forceChange.setSelected(true);

        grid.addRow(0, new Label("Username:"), usernameInput);
        grid.addRow(1, new Label("Full Name:"), fullNameInput);
        grid.addRow(2, new Label("Email:"), emailInput);
        grid.addRow(3, new Label("Temporary Password:"), passwordInput);
        grid.addRow(4, new Label("Role:"), roleCombo);
        grid.add(forceChange, 1, 5);
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == saveBtn) {
            try {
                ServiceRegistry.getInstance().getUserService().createUser(
                        usernameInput.getText(),
                        passwordInput.getText(),
                        emailInput.getText(),
                        fullNameInput.getText(),
                        roleCombo.getValue(),
                        forceChange.isSelected()
                );
                setStatus("User account created.");
                loadUsers();
            } catch (AppException | DatabaseException ex) {
                AlertUtil.showError("Create User Failed", ex.getMessage());
            }
        }
    }

    @FXML
    private void handleToggleActive() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.showWarning("Selection Required", "Select a user first.");
            return;
        }
        boolean targetState = !selected.isActive();
        String verb = targetState ? "activate" : "deactivate";
        if (!AlertUtil.confirm("Confirm Status Change",
                "Are you sure you want to " + verb + " '" + selected.getUsername() + "'?",
                targetState ? "The user will be able to sign in again." : "The user will be blocked from signing in.")) {
            return;
        }
        try {
            ServiceRegistry.getInstance().getUserService().setAccountActive(selected.getId(), targetState);
            setStatus("Updated account status for " + selected.getUsername());
            loadUsers();
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Action Blocked", ex.getMessage());
        }
    }

    @FXML
    private void handleUnlock() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.showWarning("Selection Required", "Select a locked user account.");
            return;
        }
        try {
            ServiceRegistry.getInstance().getUserService().unlockAccount(selected.getId());
            setStatus("Unlocked account: " + selected.getUsername());
            loadUsers();
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Unlock Failed", ex.getMessage());
        }
    }

    @FXML
    private void handleResetPassword() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.showWarning("Selection Required", "Select a user account first.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reset User Password");
        dialog.setHeaderText("Set a new password for " + selected.getUsername());
        ButtonType okBtn = new ButtonType("Reset Password", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(okBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        PasswordField newPass = new PasswordField();
        CheckBox forceChange = new CheckBox("Force change at next login");
        forceChange.setSelected(true);
        grid.addRow(0, new Label("New Password:"), newPass);
        grid.add(forceChange, 1, 1);
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == okBtn) {
                try {
                    ServiceRegistry.getInstance().getUserService()
                            .resetUserPassword(selected.getId(), newPass.getText(), forceChange.isSelected());
                    setStatus("Password reset for " + selected.getUsername());
                } catch (AppException | DatabaseException ex) {
                    AlertUtil.showError("Reset Failed", ex.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleDeleteUser() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertUtil.showWarning("Selection Required", "Select a user to delete.");
            return;
        }
        if (!AlertUtil.confirm("Delete User",
                "Permanently delete user '" + selected.getUsername() + "'?",
                "This action cannot be undone.")) {
            return;
        }
        try {
            ServiceRegistry.getInstance().getUserService().deleteUser(selected.getId());
            setStatus("Deleted user " + selected.getUsername());
            loadUsers();
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Delete Blocked", ex.getMessage());
        }
    }

    @FXML
    private void handleResetDemoData() {
        if (!AlertUtil.confirm("Reset Demo Data",
                "Restore all demo accounts, classes, students, attendance, marks, and fees?",
                "All modifications made in demo mode will be wiped and replaced with the original dataset.")) {
            return;
        }
        try {
            ServiceRegistry.getInstance().getUserService().resetDemoData();
            AlertUtil.showInfo("Demo Data Restored", "Demo records have been reset to their original state.");
            loadUsers();
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Reset Failed", ex.getMessage());
        }
    }

    private void loadUsers() {
        try {
            UserService userService = ServiceRegistry.getInstance().getUserService();
            Role role = "ALL".equals(roleFilterCombo.getValue()) ? null : Role.valueOf(roleFilterCombo.getValue());
            filteredUsers = userService.searchUsers(searchField.getText(), role);
            int pageCount = Math.max(1, (int) Math.ceil((double) filteredUsers.size() / PAGE_SIZE));
            pagination.setPageCount(pageCount);
            pagination.setCurrentPageIndex(0);
            renderPage(0);
        } catch (AppException | DatabaseException ex) {
            AlertUtil.showError("Load Error", ex.getMessage());
        }
    }

    private void renderPage(int pageIndex) {
        int from = pageIndex * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, filteredUsers.size());
        if (from >= filteredUsers.size()) {
            usersTable.setItems(FXCollections.observableArrayList());
        } else {
            usersTable.setItems(FXCollections.observableArrayList(filteredUsers.subList(from, to)));
        }
    }

    private void setStatus(String message) {
        if (statusMessageLabel != null) {
            statusMessageLabel.setText(message);
        }
    }
}
