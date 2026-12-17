package com.example.superplanningapp;

import com.example.superplanningapp.account.LoginScene;
import com.example.superplanningapp.db.DatabaseConnection;
import javafx.application.Application;
import javafx.stage.Stage;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) {
        stage.setTitle("SuperPlanningApp");
        stage.setWidth(1400);
        stage.setHeight(800);
        stage.setMinWidth(1000);
        stage.setMinHeight(700);
        stage.setScene(LoginScene.createLoginScene(stage));
        stage.setMaximized(true);
        stage.show();
    }

    @Override
    public void stop() {
        DatabaseConnection.closePool();
    }

    public static void main(String[] args) {
        launch();
    }
}
