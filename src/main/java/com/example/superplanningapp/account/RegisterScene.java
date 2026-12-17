package com.example.superplanningapp.account;

import com.example.superplanningapp.MenuScene;
import com.example.superplanningapp.db.Sql;
import com.example.superplanningapp.ui.Theme;
import com.example.superplanningapp.ui.Ui;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.nio.charset.StandardCharsets;

public class RegisterScene {

    public static Scene createRegisterScene(Stage stage) {
        Label heading = Ui.label("Создать аккаунт", "h2");

        TextField usernameField = new TextField();
        usernameField.setPromptText("Например, arlan");

        TextField emailField = new TextField();
        emailField.setPromptText("example@mail.com");

        TextField phoneField = Ui.phoneField();

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Минимум 6 символов");

        PasswordField confirmPasswordField = new PasswordField();
        confirmPasswordField.setPromptText("Ещё раз");

        VBox passBox = Ui.field("Пароль", passwordField, null);
        VBox confBox = Ui.field("Подтверждение", confirmPasswordField, null);
        HBox passwords = new HBox(12, passBox, confBox);
        HBox.setHgrow(passBox, Priority.ALWAYS);
        HBox.setHgrow(confBox, Priority.ALWAYS);

        Label message = Ui.wrap("", "err");
        Ui.message(message, null, false);

        Button registerButton = Ui.primary("Зарегистрироваться", null);
        registerButton.setMaxWidth(Double.MAX_VALUE);
        registerButton.setDefaultButton(true);

        Button toLogin = Ui.link("Войти");
        HBox swap = new HBox(6, Ui.label("Уже есть аккаунт?", "muted"), toLogin);
        swap.setAlignment(Pos.CENTER);

        VBox card = Ui.authCard(
                heading,
                Ui.field("Логин", usernameField, null),
                Ui.field("Email", emailField, null),
                Ui.field("Телефон", phoneField, null),
                passwords,
                message,
                registerButton,
                swap);
        VBox.setMargin(heading, new Insets(0, 0, 8, 0));
        VBox.setMargin(registerButton, new Insets(6, 0, 0, 0));

        registerButton.setOnAction(e -> {
            String username = usernameField.getText().trim();
            String email = emailField.getText().trim();
            String phone = phoneField.getText().trim();
            String password = passwordField.getText();
            String confirmPass = confirmPasswordField.getText();

            if (username.isEmpty() || email.isEmpty() || phone.length() < 18 || password.isEmpty()) {
                Ui.message(message, "Заполните все поля корректно.", false);
                return;
            }
            if (username.length() > 50 || email.length() > 100) {
                Ui.message(message, "Логин должен быть до 50 символов, email — до 100", false);
                return;
            }
            if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
                Ui.message(message, "Неверный формат email.", false);
                return;
            }
            if (password.length() < 6 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                Ui.message(message, "Пароль должен содержать от 6 символов и занимать до 72 байт", false);
                return;
            }
            if (!password.equals(confirmPass)) {
                Ui.message(message, "Пароли не совпадают.", false);
                return;
            }

            Ui.message(message, null, false);
            card.setDisable(true);
            registerButton.setText("Создаём аккаунт…");
            Ui.load(() -> UserDAO.registerUser(username, email, phone, password),
                    user -> stage.setScene(MenuScene.createMenuScene(stage, user)),
                    error -> {
                        card.setDisable(false);
                        registerButton.setText("Зарегистрироваться");
                        String feedback = error instanceof Sql.Failure sql && sql.isUniqueViolation()
                                ? "Такой логин, email или телефон уже используется"
                                : "Не удалось создать аккаунт. Проверьте PostgreSQL и настройки подключения.";
                        Ui.message(message, feedback, false);
                    });
        });

        toLogin.setOnAction(e -> stage.setScene(LoginScene.createLoginScene(stage)));

        Scene scene = Theme.scene(Ui.authScreen(card));
        Platform.runLater(usernameField::requestFocus);
        return scene;
    }
}
