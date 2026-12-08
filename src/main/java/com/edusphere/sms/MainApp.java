package com.edusphere.sms;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.config.MongoConfig;
import com.edusphere.sms.service.ServiceRegistry;
import com.edusphere.sms.util.NavigationManager;
import javafx.application.Application;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main JavaFX application entry point. Initializes MongoDB Atlas connectivity
 * gracefully and launches the Login screen via {@link NavigationManager}.
 */
public class MainApp extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(MainApp.class);

    @Override
    public void start(Stage primaryStage) {
        NavigationManager.getInstance().init(primaryStage);
        try {
            ServiceRegistry.getInstance().initialize();
        } catch (DatabaseException ex) {
            LOG.error("Database unreachable at startup: {}", ex.getMessage());
            // LoginController displays the "Unable to reach database" banner with Retry button
        }
        NavigationManager.getInstance().showLogin();
    }

    @Override
    public void stop() {
        MongoConfig.getInstance().close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
