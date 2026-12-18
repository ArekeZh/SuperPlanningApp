package com.example.superplanningapp.ui;

import com.example.superplanningapp.account.User;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.beans.value.WeakChangeListener;
import javafx.event.EventTarget;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Control;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.Locale;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.Optional;

/** Общие элементы интерфейса планировщика. */
public final class Ui {

    private static final Image VILLAGE = new Image(
            Ui.class.getResource("/com/example/superplanningapp/art/winter-village.jpg").toExternalForm());
    public static final Locale RU = Locale.forLanguageTag("ru");

    private Ui() { }

    // ------------------------------------------------------------ basics

    public static Label label(String text, String... classes) {
        Label label = new Label(text);
        addClasses(label, classes);
        return label;
    }

    /** Метка с переносом строк, которая не сжимается в «…». */
    public static Label wrap(String text, String... classes) {
        Label label = label(text, classes);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    public static void addClasses(Node node, String... classes) {
        for (String c : classes) {
            if (c != null && !c.isBlank()) node.getStyleClass().add(c);
        }
    }

    public static Region hgrow() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static Region vgrow() {
        Region r = new Region();
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    public static void fix(Region region, double size) {
        region.setMinSize(size, size);
        region.setPrefSize(size, size);
        region.setMaxSize(size, size);
    }

    public static Region dot(double size, String... classes) {
        Region dot = new Region();
        fix(dot, size);
        addClasses(dot, classes);
        return dot;
    }

    // ----------------------------------------------------------- buttons

    public static Button primary(String text, String icon) {
        return button(text, icon, "btn");
    }

    public static Button ghost(String text, String icon) {
        return button(text, icon, "btn-ghost");
    }

    private static Button button(String text, String icon, String cls) {
        Button b = new Button(text);
        b.getStyleClass().add(cls);
        b.setMnemonicParsing(false);
        if (icon != null) b.setGraphic(Icons.of(icon, 16));
        return b;
    }

    public static Button iconButton(String icon, String tooltip, String... extra) {
        Button b = new Button();
        b.getStyleClass().setAll("button", "icon-btn");
        addClasses(b, extra);
        b.setGraphic(Icons.of(icon, 18));
        if (tooltip != null) b.setTooltip(tip(tooltip));
        return b;
    }

    public static Button link(String text) {
        Button b = new Button(text);
        b.getStyleClass().setAll("button", "link-btn");
        b.setMnemonicParsing(false);
        return b;
    }

    public static Tooltip tip(String text) {
        Tooltip t = new Tooltip(text);
        t.setShowDelay(Duration.millis(350));
        return t;
    }

    // ------------------------------------------------------------- tiles

    /** Квадратная плитка с иконкой на цветном градиенте (skill-sky, skill-purple…). */
    public static StackPane skill(String icon, String variant, double size) {
        StackPane tile = new StackPane(Icons.of(icon, Math.round(size * 0.52)));
        tile.getStyleClass().addAll("skill", variant);
        fix(tile, size);
        tile.setStyle("-fx-background-radius: " + Math.round(size * 0.3) + ";");
        return tile;
    }

    public static StackPane navTile(String icon, double size) {
        StackPane tile = new StackPane(Icons.of(icon, Math.round(size * 0.56)));
        tile.getStyleClass().add("nav-tile");
        fix(tile, size);
        return tile;
    }

    public static StackPane avatar(User user, double size) {
        StackPane avatar = new StackPane();
        avatar.getStyleClass().add("avatar");
        fix(avatar, size);

        String path = user == null ? null : user.avatarPath();
        if (path != null && !path.isBlank()) {
            try {
                Image img = new Image(path, size * 2, size * 2, true, true);
                if (!img.isError() && img.getWidth() > 0) {
                    ImageView view = new ImageView(img);
                    double side = Math.min(img.getWidth(), img.getHeight());
                    view.setViewport(new Rectangle2D((img.getWidth() - side) / 2, (img.getHeight() - side) / 2, side, side));
                    view.setFitWidth(size);
                    view.setFitHeight(size);
                    view.setSmooth(true);
                    view.setClip(new Circle(size / 2, size / 2, size / 2));
                    avatar.getChildren().add(view);
                    return avatar;
                }
            } catch (Exception ignored) {
                // битый путь к фото — показываем инициал
            }
        }
        Label letter = label(initial(user), "avatar-letter");
        letter.setStyle("-fx-font-size: " + Math.round(size * 0.4) + "px;");
        avatar.getChildren().add(letter);
        return avatar;
    }

    public static String initial(User user) {
        if (user == null) return "U";
        String src = user.firstName() != null && !user.firstName().isBlank() ? user.firstName() : user.username();
        return src == null || src.isBlank() ? "U" : src.substring(0, 1).toUpperCase(RU);
    }

    /** Логотип: плитка с волнами и название. */
    public static HBox brand() {
        HBox brand = new HBox(12, skill(Icons.FIR, "brand-mark", 40), label("SuperPlanning", "brand-name"));
        brand.setAlignment(Pos.CENTER_LEFT);
        return brand;
    }

    // ------------------------------------------------- headings and pages

    public static HBox crumb(String text) {
        HBox crumb = new HBox(label(text, "crumb-text"));
        crumb.setAlignment(Pos.CENTER_LEFT);
        return crumb;
    }

    /** Заголовок страницы: подпись, крупный заголовок, вводный текст. */
    public static VBox header(String crumb, String title, String intro) {
        VBox box = new VBox();
        box.setMinWidth(0);
        if (crumb != null && !crumb.isBlank()) box.getChildren().add(crumb(crumb));
        box.setSpacing(8);
        box.getChildren().add(wrap(title, "h1"));
        if (intro != null && !intro.isBlank()) {
            Label lead = wrap(intro, "lead");
            lead.setMaxWidth(680);
            box.getChildren().add(lead);
        }
        return box;
    }

    /** Заголовок слева, кнопки действий справа, выровнены по нижнему краю. */
    public static HBox headerRow(VBox header, Node... actions) {
        HBox right = new HBox(10, actions);
        right.setAlignment(Pos.CENTER_RIGHT);
        right.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(24, header, right);
        row.setAlignment(Pos.BOTTOM_LEFT);
        HBox.setHgrow(header, Priority.ALWAYS);
        return row;
    }

    /** Прокручиваемая страница с общими отступами. */
    public static ScrollPane page(Node... children) {
        VBox content = new VBox(30, children);
        content.setPadding(new Insets(40, 52, 64, 52));
        content.setMaxWidth(1240);

        StackPane holder = new StackPane(content);
        StackPane.setAlignment(content, Pos.TOP_LEFT);
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return scroll;
    }

    // ------------------------------------------------------------- forms

    public static VBox field(String label, Control input, String hint) {
        Label caption = label(label, "fld-label");
        caption.setLabelFor(input);
        VBox box = new VBox(8, caption, input);
        if (hint != null) box.getChildren().add(wrap(hint, "hint"));
        input.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    public static TextField phoneField() {
        TextField field = new TextField("+7 ");
        field.setPromptText("+7 (___) ___-__-__");
        field.textProperty().addListener((property, previous, text) -> {
            String digits = text.replaceAll("[^\\d]", "");
            if (!digits.startsWith("7")) {
                digits = "7" + digits;
            }
            digits = digits.substring(0, Math.min(11, digits.length()));
            StringBuilder phone = new StringBuilder("+7 ");
            if (digits.length() > 1) phone.append("(").append(digits, 1, Math.min(4, digits.length()));
            if (digits.length() >= 5) phone.append(") ").append(digits, 4, Math.min(7, digits.length()));
            if (digits.length() >= 8) phone.append("-").append(digits, 7, Math.min(9, digits.length()));
            if (digits.length() >= 10) phone.append("-").append(digits.substring(9));
            String formatted = phone.toString();
            if (!formatted.equals(text)) {
                field.setText(formatted);
                field.positionCaret(formatted.length());
            }
        });
        return field;
    }

    public static <T> void load(Supplier<T> work, Consumer<T> done, Consumer<Throwable> failed) {
        CompletableFuture.supplyAsync(work).whenCompleteAsync((result, error) -> {
            if (error == null) {
                done.accept(result);
            } else {
                failed.accept(error.getCause() == null ? error : error.getCause());
            }
        }, Platform::runLater);
    }

    public static void databaseAction(Node view, Runnable work, Runnable done) {
        load(() -> {
            work.run();
            return null;
        }, ignored -> {
            if (view.getScene() != null && view.getScene().getWindow() != null) {
                done.run();
            }
        }, error -> showDatabaseError(view));
    }

    public static void showDatabaseError(Node view) {
        Scene scene = view.getScene();
        if (scene != null && scene.getWindow() != null && scene.getWindow().isShowing()) {
            error("Ошибка базы данных", "Проверьте PostgreSQL и настройки подключения, затем повторите действие.",
                    scene.getWindow());
        }
    }

    /** Показывает сообщение под формой (ошибка или успех) либо прячет его. */
    public static void message(Label label, String text, boolean ok) {
        boolean show = text != null && !text.isBlank();
        label.setText(show ? text : "");
        label.getStyleClass().removeAll("err", "ok");
        label.getStyleClass().add(ok ? "ok" : "err");
        label.setVisible(show);
        label.setManaged(show);
    }

    // -------------------------------------------------- segmented control

    public static ToggleButton seg(String text, String icon) {
        ToggleButton b = new ToggleButton(text);
        b.setMnemonicParsing(false);
        if (icon != null) b.setGraphic(Icons.of(icon, 15));
        return b;
    }

    /** Переключатель-«пилюля»: один вариант выбран всегда. */
    public static HBox segmented(ToggleButton... buttons) {
        ToggleGroup group = new ToggleGroup();
        for (ToggleButton b : buttons) b.setToggleGroup(group);
        group.selectedToggleProperty().addListener((obs, was, now) -> {
            if (now == null && was != null) was.setSelected(true);
        });
        HBox box = new HBox(buttons);
        box.getStyleClass().add("ctl");
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    /** Переключатель темы: солнце / луна. */
    private static HBox themeSwitch() {
        ToggleButton light = seg(null, Icons.SUN);
        ToggleButton dark = seg(null, Icons.MOON);
        light.setAccessibleText("Светлая тема");
        dark.setAccessibleText("Тёмная тема");
        light.setTooltip(tip("Светлая тема"));
        dark.setTooltip(tip("Тёмная тема"));
        HBox box = segmented(light, dark);
        (Theme.isDark() ? dark : light).setSelected(true);

        light.selectedProperty().addListener((o, a, on) -> { if (on) Theme.setDark(false); });
        dark.selectedProperty().addListener((o, a, on) -> { if (on) Theme.setDark(true); });

        // Если тему сменили в другом месте — показать это и здесь.
        ChangeListener<Boolean> sync = (o, a, isDark) -> (isDark ? dark : light).setSelected(true);
        box.getProperties().put("themeSync", sync);
        Theme.darkProperty().addListener(new WeakChangeListener<>(sync));
        return box;
    }

    public static VBox appearanceSettings() {
        CheckBox snow = new CheckBox("Падающий снег");
        snow.setSelected(Theme.snowProperty().get());
        snow.setOnAction(event -> Theme.setSnow(snow.isSelected()));
        HBox themeRow = new HBox(12, label("Тема", "semi"), hgrow(), themeSwitch());
        themeRow.setAlignment(Pos.CENTER_LEFT);
        Slider volume = new Slider(0, 100, Theme.musicVolumeProperty().get());
        volume.setAccessibleText("Громкость музыки");
        volume.setBlockIncrement(5);
        volume.valueProperty().addListener((obs, old, value) -> Theme.setMusicVolume(value.doubleValue()));
        Label percent = label(Math.round(volume.getValue()) + "%", "small");
        percent.textProperty().bind(Bindings.createStringBinding(
                () -> Math.round(volume.getValue()) + "%", volume.valueProperty()));
        HBox volumeRow = new HBox(10, volume, percent);
        volumeRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(volume, Priority.ALWAYS);
        Label volumeLabel = label("Громкость музыки", "semi");
        volumeLabel.setLabelFor(volume);
        return new VBox(10, crumb("Оформление"), themeRow, snow, new VBox(4, volumeLabel, volumeRow));
    }

    public static StackPane village(String variant) {
        ImageView art = new ImageView(VILLAGE);
        art.setManaged(false);
        art.setMouseTransparent(true);
        // Keep the houses in frame on wide banners as well as on the tall login poster.
        StackPane village = new StackPane(art) {
            @Override protected void layoutChildren() {
                super.layoutChildren();
                double scale = Math.max(getWidth() / VILLAGE.getWidth(), getHeight() / VILLAGE.getHeight());
                art.setFitWidth(VILLAGE.getWidth() * scale);
                art.setFitHeight(VILLAGE.getHeight() * scale);
                art.relocate((getWidth() - art.getFitWidth()) * 0.5,
                        (getHeight() - art.getFitHeight()) * 0.65);
            }
        };
        clip(village);
        village.getStyleClass().addAll("winter-village", variant);
        village.setMinWidth(0);
        return village;
    }

    public static StackPane authScreen(VBox card) {
        StackPane screen = new StackPane();
        screen.getStyleClass().add("auth-screen");

        LocalDate today = LocalDate.now();
        HBox logo = brand();
        Label date = label(today.format(DateTimeFormatter.ofPattern("d MMMM", RU)), "poster-date");
        Label weekday = label(capitalize(today.format(DateTimeFormatter.ofPattern("EEEE", RU))), "poster-weekday");
        VBox caption = new VBox(4, weekday, date);
        VBox posterText = new VBox(24, logo, caption);
        posterText.getStyleClass().add("poster-heading");
        posterText.setMaxHeight(Region.USE_PREF_SIZE);
        posterText.setPadding(new Insets(28, 40, 32, 40));
        StackPane poster = village("winter-poster");
        poster.getChildren().addAll(new Snowfall(true), posterText);
        StackPane.setAlignment(posterText, Pos.TOP_LEFT);
        HBox.setHgrow(poster, Priority.ALWAYS);

        StackPane centre = new StackPane(card);
        centre.setPadding(new Insets(20, 32, 40, 32));
        ScrollPane scroll = new ScrollPane(centre);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        StackPane form = new StackPane(scroll);
        form.getStyleClass().add("winter-form");
        form.setMinWidth(460);
        form.prefWidthProperty().bind(screen.widthProperty().multiply(0.42));
        screen.getChildren().add(new HBox(poster, form));
        appear(card);
        return screen;
    }

    public static VBox authCard(Node... children) {
        VBox card = new VBox(16, children);
        card.getStyleClass().add("auth-card");
        card.setMaxWidth(452);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        return card;
    }

    // --------------------------------------------------------- dialogs

    /** Подтверждение «Удалить?» / «Покинуть?». */
    public static boolean confirm(String header, String content, String okText, boolean danger, Window owner) {
        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.NONE, content, cancel, ok);
        alert.setTitle(header);
        alert.setHeaderText(header);
        Theme.dialog(alert, owner);
        if (danger) alert.getDialogPane().lookupButton(ok).getStyleClass().add("danger");
        return alert.showAndWait().orElse(cancel) == ok;
    }

    public static void error(String header, String content, Window owner) {
        ButtonType ok = new ButtonType("Понятно", ButtonBar.ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.NONE, content, ok);
        alert.setTitle("Ошибка");
        alert.setHeaderText(header);
        Theme.dialog(alert, owner);
        alert.showAndWait();
    }

    /** Окно с одним полем ввода. Пустое значение не принимается. */
    public static Optional<String> prompt(String header, String lead, String fieldLabel, String initial,
                                          String placeholder, String okText, Window owner) {
        TextField input = new TextField(initial == null ? "" : initial);
        input.setPromptText(placeholder);
        VBox box = new VBox(14);
        if (lead != null) box.getChildren().add(wrap(lead, "muted"));
        box.getChildren().add(field(fieldLabel, input, null));
        boolean ok = form(header, okText, box,
                Bindings.createBooleanBinding(() -> input.getText().trim().isEmpty(), input.textProperty()),
                input, owner);
        return ok ? Optional.of(input.getText().trim()) : Optional.empty();
    }

    /** Окно с произвольной формой; кнопка подтверждения заблокирована, пока invalid = true. */
    public static boolean form(String header, String okText, Node content, ObservableValue<Boolean> invalid,
                               Node focus, Window owner) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(header);
        dialog.setHeaderText(header);
        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(cancel, ok);
        if (content instanceof Region r) r.setPrefWidth(420);
        dialog.getDialogPane().setContent(content);
        if (invalid != null) dialog.getDialogPane().lookupButton(ok).disableProperty().bind(Bindings.createBooleanBinding(
                () -> Boolean.TRUE.equals(invalid.getValue()), invalid));
        Theme.dialog(dialog, owner);
        if (focus != null) Platform.runLater(focus::requestFocus);
        return dialog.showAndWait().orElse(cancel) == ok;
    }

    // ------------------------------------------------------------ motion

    public static void appear(Node node) {
        node.setOpacity(0);
        FadeTransition fade = new FadeTransition(Duration.millis(160), node);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);
        fade.play();
    }

    public static void clip(Region region) {
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(region.widthProperty());
        clip.heightProperty().bind(region.heightProperty());
        region.setClip(clip);
    }

    /** Клик пришёлся на кнопку (или помеченный узел) внутри карточки? */
    public static boolean isInteractive(EventTarget target, Node stopAt) {
        Node n = target instanceof Node node ? node : null;
        while (n != null && n != stopAt) {
            if (n instanceof ButtonBase || n.getStyleClass().contains("interactive")) return true;
            n = n.getParent();
        }
        return false;
    }

    public static String capitalize(String s) {
        return s == null || s.isEmpty() ? s : s.substring(0, 1).toUpperCase(RU) + s.substring(1);
    }
}
