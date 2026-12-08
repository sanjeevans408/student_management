package com.edusphere.sms.util;

import com.edusphere.sms.config.AppConfig;
import javafx.scene.Scene;

import java.util.Objects;

/**
 * Manages runtime switching between Light and Dark CSS themes.
 */
public final class ThemeManager {

    private static final ThemeManager INSTANCE = new ThemeManager();

    private static final String COMMON_CSS = "/css/common.css";
    private static final String LIGHT_CSS = "/css/light-theme.css";
    private static final String DARK_CSS = "/css/dark-theme.css";

    private boolean darkMode;

    private ThemeManager() {
        this.darkMode = "dark".equalsIgnoreCase(AppConfig.getInstance().getDefaultTheme());
    }

    public static ThemeManager getInstance() {
        return INSTANCE;
    }

    public boolean isDarkMode() {
        return darkMode;
    }

    public void setDarkMode(boolean darkMode, Scene scene) {
        this.darkMode = darkMode;
        applyTheme(scene);
    }

    public void toggle(Scene scene) {
        this.darkMode = !this.darkMode;
        applyTheme(scene);
    }

    public void applyTheme(Scene scene) {
        if (scene == null) {
            return;
        }
        scene.getStylesheets().clear();
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource(COMMON_CSS)).toExternalForm());
        String themePath = darkMode ? DARK_CSS : LIGHT_CSS;
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource(themePath)).toExternalForm());
    }
}
