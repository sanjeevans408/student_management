package com.edusphere.sms;

/**
 * Fat-JAR launcher that delegates to {@link MainApp} without extending
 * {@code javafx.application.Application}, allowing direct {@code java -jar} execution.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        MainApp.main(args);
    }
}
