package com.example.superplanningapp;

import com.example.superplanningapp.account.LoginScene;
import com.example.superplanningapp.account.RememberedLogin;
import com.example.superplanningapp.account.User;
import com.example.superplanningapp.account.UserDAO;
import com.example.superplanningapp.habits.HabitTrackerScene;
import com.example.superplanningapp.trello.Board;
import com.example.superplanningapp.trello.TrelloBoardScene;
import com.example.superplanningapp.trello.TrelloHomeScene;
import com.example.superplanningapp.ui.Icons;
import com.example.superplanningapp.ui.ChristmasMusic;
import com.example.superplanningapp.ui.Theme;
import com.example.superplanningapp.ui.Snowfall;
import com.example.superplanningapp.ui.Ui;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Оболочка приложения: боковое меню слева, текущий раздел справа. */
public class MenuScene {

    private static final double WIDE = 272;
    private static final double NARROW = 88;

    private static Stage currentStage;
    private static User currentUser;
    private static StackPane rootStack;
    private static StackPane contentHost;
    private static VBox sidebar;
    private static boolean collapsed;

    private static final Map<String, HBox> navItems = new LinkedHashMap<>();
    private static final List<Node> expandedOnly = new ArrayList<>();
    private static final List<Node> collapsedOnly = new ArrayList<>();
    private static HBox topBar;
    private static Button logoutBtn;
    private static ChristmasMusic music;
    private static StackPane acctAvatarHost;
    private static Label acctName;

    public static Scene createMenuScene(Stage stage, User user) {
        currentStage = stage;
        currentUser = user;
        collapsed = false;
        ChatScene.resetSession(); // новый вход — новая переписка с ассистентом
        navItems.clear();
        expandedOnly.clear();
        collapsedOnly.clear();

        contentHost = new StackPane();
        StackPane desk = new StackPane(new Snowfall(false), contentHost);
        desk.getStyleClass().add("main");
        sidebar = buildSidebar();

        BorderPane shell = new BorderPane(desk);
        shell.setLeft(sidebar);
        rootStack = new StackPane(shell);

        showHome();
        return Theme.scene(rootStack, 1400, 900);
    }

    public static Stage getStage() { return currentStage; }

    /** Показать вид в правой части окна. */
    private static void setContent(Node view) {
        contentHost.getChildren().setAll(view);
    }

    // ---------------------------------------------------------- navigation

    public static void showHome() {
        select("home");
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Ui.RU));
        VBox header = Ui.header(null, "Главная", Ui.capitalize(today));
        StackPane banner = Ui.village("winter-banner");
        Region shade = new Region();
        shade.getStyleClass().add("banner-shade");
        banner.setMinHeight(180);
        banner.setPrefHeight(200);
        banner.getChildren().addAll(shade, new Snowfall(true), header);
        header.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(header, Pos.CENTER_LEFT);
        StackPane.setMargin(header, new Insets(24, 32, 24, 32));
        VBox rows = new VBox(12,
                homeRow(Icons.KANBAN, "Доски", "Списки задач и совместная работа", MenuScene::openBoards),
                homeRow(Icons.HABITS, "Привычки", "Календарь и отметки о выполнении", MenuScene::openHabits),
                homeRow(Icons.SPARKLES, "AI-ассистент", "Планирование и создание досок с Gemini", MenuScene::openAI));
        setContent(Ui.page(banner, new TodayView(currentUser.id()), rows));
    }

    public static void openBoards() {
        select("boards");
        setContent(TrelloHomeScene.createTrelloHomeView(currentUser));
    }

    /** Открыть конкретную доску (например, только что созданную ассистентом). */
    public static void openBoard(Board board) {
        select("boards");
        setContent(TrelloBoardScene.createBoardView(board, currentUser.id()));
    }

    public static void openHabits() {
        select("habits");
        setContent(HabitTrackerScene.createHabitsView(currentUser));
    }

    public static void openAI() {
        select("ai");
        setContent(ChatScene.createChatView(currentUser));
    }

    private static void select(String key) {
        navItems.forEach((k, item) -> {
            item.getStyleClass().remove("active");
            if (k.equals(key)) item.getStyleClass().add("active");
        });
    }

    private static HBox homeRow(String icon, String title, String description, Runnable open) {
        VBox text = new VBox(4, Ui.label(title, "row-title"), Ui.label(description, "row-meta"));
        text.setAlignment(Pos.CENTER_LEFT);
        HBox row = new HBox(12, Ui.navTile(icon, 36), text, Ui.hgrow(), Icons.of(Icons.CHEVRON_RIGHT, 16));
        row.getStyleClass().addAll("row", "home-action");
        row.setAlignment(Pos.CENTER_LEFT);
        activateOnInput(row, title, open);
        return row;
    }

    // ------------------------------------------------------------- sidebar

    private static VBox buildSidebar() {
        VBox side = new VBox();
        side.getStyleClass().add("sidebar");
        setSidebarWidth(side, WIDE);
        Ui.clip(side);

        // Логотип и кнопка сворачивания
        HBox brand = Ui.brand();
        Button collapseBtn = Ui.iconButton(Icons.MENU, "Свернуть / развернуть меню");
        collapseBtn.setOnAction(e -> toggleSidebar());
        Region brandSpacer = Ui.hgrow();
        topBar = new HBox(4, brand, brandSpacer, collapseBtn);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(24, 16, 0, 20));
        expandedOnly.add(brand);
        expandedOnly.add(brandSpacer);

        VBox nav = new VBox(4,
                navItem("home", Icons.HOME, "Главная", MenuScene::showHome),
                navItem("boards", Icons.KANBAN, "Доски", MenuScene::openBoards),
                navItem("habits", Icons.HABITS, "Привычки", MenuScene::openHabits),
                navItem("ai", Icons.SPARKLES, "AI-ассистент", MenuScene::openAI));
        nav.setPadding(new Insets(24, 16, 0, 16));

        HBox acct = buildAccountCard();

        logoutBtn = Ui.ghost("Выйти", Icons.LOGOUT);
        logoutBtn.setMaxWidth(Double.MAX_VALUE);
        logoutBtn.setTooltip(Ui.tip("Выйти из аккаунта"));
        logoutBtn.setOnAction(event -> {
            Stage stage = currentStage;
            logoutBtn.setDisable(true);
            Ui.load(() -> {
                RememberedLogin.forget();
                return null;
            }, ignored -> stage.setScene(LoginScene.createLoginScene(stage)),
                    error -> {
                        stage.setScene(LoginScene.createLoginScene(stage));
                        Ui.error("Выход", "Вход на этом компьютере сброшен. Сервер не подтвердил отзыв токена.", stage);
                    });
        });

        music = new ChristmasMusic();
        VBox foot = new VBox(10, acct, logoutBtn);
        foot.setPadding(new Insets(18, 14, 8, 14));

        side.getChildren().addAll(topBar, nav, Ui.vgrow(), foot, music);
        return side;
    }

    private static HBox navItem(String key, String icon, String text, Runnable action) {
        Label label = Ui.label(text, "nav-text");
        expandedOnly.add(label);
        HBox item = new HBox(Ui.navTile(icon, 36), label);
        item.getStyleClass().add("nav-item");
        Tooltip.install(item, Ui.tip(text));
        activateOnInput(item, text, action);
        navItems.put(key, item);
        return item;
    }

    private static HBox buildAccountCard() {
        acctAvatarHost = new StackPane(Ui.avatar(currentUser, 40));
        acctName = Ui.label(currentUser.displayName(), "acct-name");
        VBox who = new VBox(1, acctName, Ui.label("Профиль и настройки", "muted", "small"));
        who.setMinWidth(0);
        expandedOnly.add(who);
        HBox acct = new HBox(acctAvatarHost, who);
        acct.getStyleClass().add("acct");
        activateOnInput(acct, "Профиль и настройки", MenuScene::showProfileOverlay);
        Tooltip.install(acct, Ui.tip("Профиль и настройки"));
        return acct;
    }

    private static void activateOnInput(HBox control, String label, Runnable action) {
        control.setAccessibleRole(javafx.scene.AccessibleRole.BUTTON);
        control.setAccessibleText(label);
        control.setFocusTraversable(true);
        control.setOnMouseClicked(event -> {
            if (event.getButton() == javafx.scene.input.MouseButton.PRIMARY) action.run();
        });
        control.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE) {
                action.run();
                event.consume();
            }
        });
    }

    private static void refreshAccountCard() {
        acctAvatarHost.getChildren().setAll(Ui.avatar(currentUser, 40));
        acctName.setText(currentUser.displayName());
    }

    private static void toggleSidebar() {
        collapsed = !collapsed;
        setSidebarWidth(sidebar, collapsed ? NARROW : WIDE);
        applyCollapsed();
    }

    private static void applyCollapsed() {
        for (Node n : expandedOnly) { n.setVisible(!collapsed); n.setManaged(!collapsed); }
        for (Node n : collapsedOnly) { n.setVisible(collapsed); n.setManaged(collapsed); }
        topBar.setAlignment(collapsed ? Pos.CENTER : Pos.CENTER_LEFT);
        topBar.setPadding(collapsed ? new Insets(24, 0, 0, 0) : new Insets(24, 16, 0, 20));
        navItems.values().forEach(i -> i.setAlignment(collapsed ? Pos.CENTER : Pos.CENTER_LEFT));
        music.setCompact(collapsed);
        logoutBtn.setContentDisplay(collapsed ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT);
    }

    private static void setSidebarWidth(VBox side, double w) {
        side.setMinWidth(w);
        side.setPrefWidth(w);
        side.setMaxWidth(w);
    }

    // ------------------------------------------------------------- profile

    private static void showProfileOverlay() {
        StackPane scrim = new StackPane();
        scrim.getStyleClass().add("scrim");

        VBox panel = new VBox();
        panel.getStyleClass().add("profile-panel");
        panel.setPrefWidth(400);
        panel.setMaxWidth(400);
        StackPane.setAlignment(panel, Pos.CENTER_LEFT);

        Button closeBtn = Ui.iconButton(Icons.ARROW_LEFT, "Закрыть");
        HBox head = new HBox(10, closeBtn, Ui.label("Профиль", "h3"));
        head.setAlignment(Pos.CENTER_LEFT);
        head.setPadding(new Insets(20, 22, 6, 18));

        VBox body = new VBox(24);
        body.setPadding(new Insets(10, 26, 28, 26));
        ScrollPane scroll = new ScrollPane(body);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, javafx.scene.layout.Priority.ALWAYS);

        panel.getChildren().addAll(head, scroll);
        scrim.getChildren().add(panel);
        fillProfile(body);

        Runnable close = () -> {
            TranslateTransition out = new TranslateTransition(Duration.millis(200), panel);
            out.setToX(-8);
            FadeTransition fade = new FadeTransition(Duration.millis(200), scrim);
            fade.setToValue(0);
            ParallelTransition both = new ParallelTransition(out, fade);
            both.setOnFinished(ev -> rootStack.getChildren().remove(scrim));
            both.play();
        };
        closeBtn.setOnAction(e -> close.run());
        scrim.setOnMouseClicked(e -> { if (e.getTarget() == scrim) close.run(); });
        scrim.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) close.run(); });

        rootStack.getChildren().add(scrim);
        scrim.requestFocus();

        panel.setTranslateX(-8);
        TranslateTransition in = new TranslateTransition(Duration.millis(160), panel);
        in.setToX(0);
        in.setInterpolator(Interpolator.SPLINE(0.22, 1, 0.36, 1));
        scrim.setOpacity(0);
        FadeTransition fadeIn = new FadeTransition(Duration.millis(160), scrim);
        fadeIn.setToValue(1);
        new ParallelTransition(in, fadeIn).play();
    }

    private static void fillProfile(VBox body) {
        body.getChildren().clear();

        Button camBtn = new Button();
        camBtn.getStyleClass().setAll("button", "cam-btn");
        camBtn.setGraphic(Icons.of(Icons.CAMERA, 16));
        camBtn.setTooltip(Ui.tip("Сменить фото"));
        camBtn.setOnAction(e -> {
            editPhoto(body);
        });
        StackPane avatar = new StackPane(Ui.avatar(currentUser, 116), camBtn);
        StackPane.setAlignment(camBtn, Pos.BOTTOM_RIGHT);
        avatar.setMaxSize(122, 122);

        VBox who = new VBox(4, Ui.label(currentUser.displayName(), "h2"),
                Ui.label("@" + currentUser.username(), "mono"));
        who.setAlignment(Pos.CENTER);
        VBox top = new VBox(16, avatar, who);
        top.setAlignment(Pos.CENTER);
        top.setPadding(new Insets(8, 0, 0, 0));

        String bday = currentUser.birthday() != null && !currentUser.birthday().isBlank()
                ? currentUser.birthday() : "Не указан";
        String phone = currentUser.phone() != null && !currentUser.phone().isBlank()
                ? currentUser.phone() : "Не указан";

        VBox rows = new VBox(8,
                Ui.crumb("Данные"),
                profileRow(Icons.USER, currentUser.displayName(), "Имя и фамилия", () -> {
                    editName(body);
                }),
                profileRow(Icons.CALENDAR, bday, "День рождения", () -> {
                    editBirthday(body);
                }),
                profileRow(Icons.PHONE, phone, "Телефон", null),
                profileRow(Icons.MAIL, currentUser.email(), "E-mail", null));

        body.getChildren().addAll(top, Ui.appearanceSettings(), rows);
    }

    private static HBox profileRow(String icon, String value, String subtitle, Runnable onEdit) {
        VBox text = new VBox(2, Ui.label(value, "semi"), Ui.label(subtitle, "mono"));
        text.setMinWidth(0);
        HBox row = new HBox(14, Ui.navTile(icon, 36), text, Ui.hgrow());
        row.getStyleClass().addAll("row", "static");
        row.setPadding(new Insets(10, 10, 10, 10));
        if (onEdit != null) {
            Button edit = Ui.iconButton(Icons.PENCIL, "Изменить");
            edit.setOnAction(e -> onEdit.run());
            row.getChildren().add(edit);
        }
        return row;
    }

    private static void editName(VBox profile) {
        TextField first = new TextField(currentUser.firstName());
        TextField last = new TextField(currentUser.lastName());
        VBox form = new VBox(12, Ui.field("Имя", first, null), Ui.field("Фамилия", last, null));
        boolean ok = Ui.form("Имя и фамилия", "Сохранить", form,
                Bindings.createBooleanBinding(() -> first.getText().isBlank()
                                || first.getText().trim().length() > 50 || last.getText().trim().length() > 50,
                        first.textProperty(), last.textProperty()), first, currentStage);
        if (!ok) return;
        int id = currentUser.id();
        String firstName = first.getText().trim();
        String lastName = last.getText().trim();
        saveProfile(profile, () -> UserDAO.updateName(id, firstName, lastName));
    }

    private static void editBirthday(VBox profile) {
        Ui.prompt("День рождения", "Дата в формате ДД.ММ.ГГГГ", "Дата",
                currentUser.birthday(), "01.01.2000", "Сохранить", currentStage).ifPresent(date -> {
            try {
                LocalDate.parse(date, DateTimeFormatter.ofPattern("dd.MM.uuuu")
                        .withResolverStyle(java.time.format.ResolverStyle.STRICT));
            } catch (java.time.format.DateTimeParseException error) {
                Ui.error("Дата рождения", "Введите корректную дату в формате ДД.ММ.ГГГГ.", currentStage);
                return;
            }
            int id = currentUser.id();
            saveProfile(profile, () -> UserDAO.updateBirthday(id, date));
        });
    }

    private static void editPhoto(VBox profile) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Выберите фото");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Изображения", "*.png", "*.jpg", "*.jpeg"));
        File photo = chooser.showOpenDialog(currentStage);
        if (photo == null) return;
        int id = currentUser.id();
        String path = photo.toURI().toString();
        saveProfile(profile, () -> UserDAO.updatePhoto(id, path));
    }

    private static void saveProfile(VBox profile, Runnable change) {
        int id = currentUser.id();
        profile.setDisable(true);
        Ui.load(() -> {
            change.run();
            return UserDAO.getUserById(id);
        }, saved -> {
            profile.setDisable(false);
            if (saved == null || currentUser == null || currentUser.id() != id) return;
            currentUser = saved;
            fillProfile(profile);
            refreshAccountCard();
        }, error -> {
            profile.setDisable(false);
            Ui.showDatabaseError(profile);
        });
    }
}
