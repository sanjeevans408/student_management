package com.edusphere.sms.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Loads application and MongoDB configuration from {@code config.properties}
 * and environment variables. Environment variables take precedence over file values.
 */
public final class AppConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AppConfig.class);
    private static final String CONFIG_FILE = "config.properties";

    private static final AppConfig INSTANCE = new AppConfig();

    private final Properties properties = new Properties();

    private AppConfig() {
        loadProperties();
    }

    public static AppConfig getInstance() {
        return INSTANCE;
    }

    private void loadProperties() {
        Path externalPath = Paths.get(CONFIG_FILE);
        if (Files.exists(externalPath)) {
            try (InputStream in = new FileInputStream(externalPath.toFile())) {
                properties.load(in);
                LOG.info("Loaded configuration from {}", externalPath.toAbsolutePath());
                return;
            } catch (IOException e) {
                LOG.warn("Failed to read external {}: {}", CONFIG_FILE, e.getMessage());
            }
        }

        try (InputStream in = getClass().getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (in != null) {
                properties.load(in);
                LOG.info("Loaded configuration from classpath {}", CONFIG_FILE);
            } else {
                LOG.info("No {} found; relying on environment variables and defaults.", CONFIG_FILE);
            }
        } catch (IOException e) {
            LOG.warn("Error loading classpath {}: {}", CONFIG_FILE, e.getMessage());
        }
    }

    /**
     * Reloads properties from disk (useful after config updates or in tests).
     */
    public synchronized void reload() {
        properties.clear();
        loadProperties();
    }

    public String getMongoUri() {
        return getString("MONGO_URI", "mongodb.uri", "");
    }

    public String getMongoDatabase() {
        return getString("MONGO_DATABASE", "mongodb.database", "student_management");
    }

    public int getConnectTimeoutMs() {
        return getInt("MONGO_CONNECT_TIMEOUT_MS", "mongodb.connect.timeout.ms", 10_000);
    }

    public int getServerSelectionTimeoutMs() {
        return getInt("MONGO_SERVER_SELECTION_TIMEOUT_MS", "mongodb.server.selection.timeout.ms", 10_000);
    }

    public boolean isDemoEnabled() {
        String raw = getString("DEMO_ENABLED", "demo.enabled", "true");
        return Boolean.parseBoolean(raw);
    }

    public int getDemoSessionTtlMinutes() {
        return getInt("DEMO_SESSION_TTL_MINUTES", "demo.session.ttl.minutes", 30);
    }

    public String getAppName() {
        return getString("APP_NAME", "app.name", "EduSphere Student Management System");
    }

    public String getDefaultTheme() {
        return getString("APP_DEFAULT_THEME", "app.default.theme", "light");
    }

    private String getString(String envKey, String propKey, String defaultValue) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String propVal = properties.getProperty(propKey);
        if (propVal != null && !propVal.isBlank()) {
            return propVal.trim();
        }
        return defaultValue;
    }

    private int getInt(String envKey, String propKey, int defaultValue) {
        String raw = getString(envKey, propKey, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            LOG.warn("Invalid integer for {}/{}: '{}', using default {}", envKey, propKey, raw, defaultValue);
            return defaultValue;
        }
    }
}
