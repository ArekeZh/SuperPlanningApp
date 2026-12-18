package com.example.superplanningapp.account;

import com.example.superplanningapp.MenuScene;
import com.example.superplanningapp.ui.Theme;
import com.example.superplanningapp.ui.Ui;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class LoginScene {

    public static Scene createLoginScene(Stage stage) {
        return create(stage, false);
    }

    public static Scene startupScene(Stage stage) {
        return create(stage, true);
    }

    private static Scene create(Stage stage, boolean trySavedLogin) {
        Label heading = Ui.label("Вход в планировщик", "h2");

        TextField loginField = new TextField();
        loginField.setPromptText("Логин, email или телефон");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Ваш пароль");

        CheckBox remember = new CheckBox("Запомнить меня на этом компьютере");
        remember.getStyleClass().add("remember-login");
        Label message = Ui.wrap("", "err");
        Ui.message(message, null, false);

        Button loginButton = Ui.primary("Войти", null);
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setDefaultButton(true);

        Button toRegister = Ui.link("Создать аккаунт");
        HBox swap = new HBox(6, Ui.label("Нет аккаунта?", "muted"), toRegister);
        swap.setAlignment(Pos.CENTER);

        VBox card = Ui.authCard(
                heading,
                Ui.field("Логин", loginField, null),
                Ui.field("Пароль", passwordField, null),
                remember,
                message,
                loginButton,
                swap);
        VBox.setMargin(heading, new Insets(0, 0, 8, 0));
        VBox.setMargin(loginButton, new Insets(6, 0, 0, 0));

        loginButton.setOnAction(e -> {
            String loginInput = loginField.getText().trim();
            String password = passwordField.getText();
            if (loginInput.isEmpty() || password.isEmpty()) {
                Ui.message(message, "Заполните оба поля.", false);
                return;
            }
            Ui.message(message, null, false);
            card.setDisable(true);
            loginButton.setText("Входим…");
            boolean saveLogin = remember.isSelected();
            Ui.load(() -> {
                User user = UserDAO.loginUser(loginInput, password);
                if (user != null) {
                    if (saveLogin) RememberedLogin.save(user);
                    else RememberedLogin.forget();
                }
                return user;
            }, user -> {
                card.setDisable(false);
                loginButton.setText("Войти");
                if (user == null) {
                    Ui.message(message, "Неверный логин или пароль", false);
                } else {
                    stage.setScene(MenuScene.createMenuScene(stage, user));
                }
            }, error -> {
                card.setDisable(false);
                loginButton.setText("Войти");
                Ui.message(message, "Не удалось войти. Проверьте PostgreSQL и настройки подключения.", false);
            });
        });

        toRegister.setOnAction(e -> stage.setScene(RegisterScene.createRegisterScene(stage)));

        Scene scene = Theme.scene(Ui.authScreen(card));
        if (trySavedLogin && RememberedLogin.isSaved()) {
            card.setDisable(true);
            loginButton.setText("Входим…");
            Ui.load(RememberedLogin::restore, user -> {
                if (stage.getScene() != scene) return;
                if (user != null) {
                    stage.setScene(MenuScene.createMenuScene(stage, user));
                } else {
                    card.setDisable(false);
                    loginButton.setText("Войти");
                    loginField.requestFocus();
                }
            }, error -> {
                card.setDisable(false);
                loginButton.setText("Войти");
                Ui.message(message, "Автовход недоступен. Войдите с паролем.", false);
            });
        } else {
            Platform.runLater(loginField::requestFocus);
        }
        return scene;
    }
}
