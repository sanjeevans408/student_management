package com.edusphere.sms.util;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Objects;

/**
 * Central JavaFX view router for top-level windows, modal dialogs, and main content pane switching.
 */
public final class NavigationManager {

    private static final Logger LOG = LoggerFactory.getLogger(NavigationManager.class);
    private static final NavigationManager INSTANCE = new NavigationManager();

    private Stage primaryStage;
    private StackPane contentArea;

    private NavigationManager() {
    }

    public static NavigationManager getInstance() {
        return INSTANCE;
    }

    public void init(Stage stage) {
        this.primaryStage = stage;
    }

    public void setContentArea(StackPane contentArea) {
        this.contentArea = contentArea;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    public void showLogin() {
        loadScene("/fxml/login.fxml", "EduSphere SMS — Sign In", 1080, 720, false);
    }

    public void showMainLayout() {
        loadScene("/fxml/main-layout.fxml", "EduSphere Student Management System", 1360, 860, true);
    }

    public void showForcePasswordChangeModal(Runnable onSuccess) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource("/fxml/change-password.fxml")));
            Parent root = loader.load();
            Stage modal = new Stage();
            modal.initOwner(primaryStage);
            modal.initModality(Modality.APPLICATION_MODAL);
            modal.setTitle("Password Change Required");
            Scene scene = new Scene(root, 460, 380);
            ThemeManager.getInstance().applyTheme(scene);
            modal.setScene(scene);
            modal.setResizable(false);
            Object controller = loader.getController();
            if (controller instanceof com.edusphere.sms.controller.ChangePasswordController cpc) {
                cpc.setOnSuccess(() -> {
                    modal.close();
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                });
            }
            modal.showAndWait();
        } catch (IOException e) {
            LOG.error("Failed to open change-password modal", e);
            AlertUtil.showError("Navigation Error", "Unable to open password change dialog.");
        }
    }

    public void navigateContent(String fxmlPath) {
        if (contentArea == null) {
            LOG.warn("Content area is not bound; cannot navigate to {}", fxmlPath);
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource(fxmlPath)));
            Parent view = loader.load();
            contentArea.getChildren().setAll(view);
        } catch (IOException e) {
            LOG.error("Failed to load content view {}", fxmlPath, e);
            AlertUtil.showError("View Error", "Unable to load screen: " + fxmlPath);
        }
    }

    private void loadScene(String fxmlPath, String title, double width, double height, boolean maximized) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource(fxmlPath)));
            Parent root = loader.load();
            Scene scene = new Scene(root, width, height);
            ThemeManager.getInstance().applyTheme(scene);
            primaryStage.setTitle(title);
            primaryStage.setScene(scene);
            primaryStage.setMinWidth(980);
            primaryStage.setMinHeight(660);
            primaryStage.setMaximized(maximized);
            if (!primaryStage.isShowing()) {
                primaryStage.show();
            }
        } catch (IOException e) {
            LOG.error("Failed to load scene {}", fxmlPath, e);
            AlertUtil.showError("Fatal UI Error", "Could not load view " + fxmlPath + ": " + e.getMessage());
        }
    }
}
