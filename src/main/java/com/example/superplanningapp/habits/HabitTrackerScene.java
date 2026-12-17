package com.example.superplanningapp.habits;

import com.example.superplanningapp.MenuScene;
import com.example.superplanningapp.account.User;
import com.example.superplanningapp.ui.Icons;
import com.example.superplanningapp.ui.Ui;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public class HabitTrackerScene {

    private final User currentUser;
    private LocalDate selectedDate = LocalDate.now();
    private YearMonth currentYearMonth = YearMonth.from(selectedDate);

    // === UI ===
    private Label monthYearLabel;
    private Label listTitleLabel;
    private GridPane calendarGrid;
    private VBox habitsListContainer;
    private Label progressPercentLabel;
    private Label progressCountLabel;
    private Label perfectDaysLabel;
    private ProgressBar dayProgress;
    private ProgressIndicator loadingSpinner;

    private Map<Integer, Integer> monthlyStats = Map.of();
    private List<Habit> habits = List.of();
    private boolean loading;

    private HabitTrackerScene(User user) {
        currentUser = user;
    }

    public static Node createHabitsView(User user) {
        return new HabitTrackerScene(user).build();
    }

    private Node build() {
        Button addHabitBtn = Ui.primary("Новая привычка", Icons.PLUS);
        addHabitBtn.setOnAction(e -> showAddHabitDialog());
        HBox head = Ui.headerRow(Ui.header(null, "Привычки", null),
                addHabitBtn);

        progressPercentLabel = Ui.label("0%", "stat-value");
        dayProgress = new ProgressBar(0);
        dayProgress.setMaxWidth(Double.MAX_VALUE);
        dayProgress.setPrefHeight(8);
        progressCountLabel = Ui.label("0 / 0", "stat-value");
        perfectDaysLabel = Ui.label("0", "stat-value");
        HBox stats = new HBox(16,
                stat(Icons.CHART, "skill-sky", "Прогресс за день", progressPercentLabel, dayProgress),
                stat(Icons.HABITS, "skill-green", "Выполнено", progressCountLabel,
                        Ui.label("привычек на выбранный день", "row-meta")),
                stat(Icons.FLAME, "skill-amber", "Идеальные дни", perfectDaysLabel,
                        Ui.label("в этом месяце сделано всё", "row-meta")));

        monthYearLabel = Ui.label("", "h3");
        loadingSpinner = new ProgressIndicator();
        Ui.fix(loadingSpinner, 18);
        loadingSpinner.setVisible(false);

        Button prevMonthBtn = Ui.iconButton(Icons.CHEVRON_LEFT, "Предыдущий месяц");
        prevMonthBtn.setOnAction(e -> showMonth(-1));
        Button nextMonthBtn = Ui.iconButton(Icons.CHEVRON_RIGHT, "Следующий месяц");
        nextMonthBtn.setOnAction(e -> showMonth(1));
        Button todayBtn = Ui.ghost("Сегодня", null);
        todayBtn.getStyleClass().add("btn-sm");
        todayBtn.setOnAction(e -> {
            if (!loading) loadDate(LocalDate.now());
        });
        HBox calHead = new HBox(8, monthYearLabel, loadingSpinner, Ui.hgrow(), todayBtn, prevMonthBtn, nextMonthBtn);
        calHead.setAlignment(Pos.CENTER_LEFT);

        calendarGrid = new GridPane();
        calendarGrid.setHgap(6);
        calendarGrid.setVgap(6);
        for (int i = 0; i < 7; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7);
            cc.setHgrow(Priority.ALWAYS);
            cc.setHalignment(HPos.CENTER);
            calendarGrid.getColumnConstraints().add(cc);
        }

        HBox legend = new HBox(18,
                legendItem("full", "Выполнено"),
                legendItem("partial", "Частично"),
                legendItem("none", "Без отметок"));
        legend.setAlignment(Pos.CENTER_LEFT);

        VBox calCard = new VBox(18, calHead, calendarGrid, legend);
        calCard.getStyleClass().addAll("platform", "elev");
        calCard.setMinWidth(370);
        calCard.setPrefWidth(420);
        calCard.setMaxWidth(440);

        listTitleLabel = Ui.label("", "h3");
        habitsListContainer = new VBox(10);
        VBox listCard = new VBox(16, new VBox(4, Ui.label("Выбранный день", "mono"), listTitleLabel), habitsListContainer);
        listCard.getStyleClass().addAll("platform", "elev");
        listCard.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(listCard, Priority.ALWAYS);

        // Две колонки на широком окне, одна — на узком.
        HBox wide = new HBox(20);
        VBox narrow = new VBox(20);
        StackPane body = new StackPane(wide);
        wide.getChildren().setAll(calCard, listCard);
        body.widthProperty().addListener((o, a, w) -> {
            Pane target = w.doubleValue() < 860 ? narrow : wide;
            if (calCard.getParent() != target) {
                target.getChildren().setAll(calCard, listCard);
                body.getChildren().setAll(target);
            }
        });

        updateMonthLabel();
        updateListTitle();
        Node page = Ui.page(head, stats, body);
        loadDate(selectedDate);
        return page;
    }

    private VBox stat(String icon, String variant, String title, Label value, Node extra) {
        HBox top = new HBox(10, Ui.skill(icon, variant, 30), Ui.label(title, "mono"));
        top.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(8, top, value, extra);
        box.getStyleClass().add("stat");
        box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private HBox legendItem(String kind, String text) {
        HBox item = new HBox(7, Ui.dot(9, "legend-dot", kind), Ui.label(text, "muted", "small"));
        item.setAlignment(Pos.CENTER_LEFT);
        return item;
    }

    private void showMonth(int offset) {
        if (!loading) {
            loadDate(currentYearMonth.plusMonths(offset).atDay(1));
        }
    }

    private void loadDate(LocalDate date) {
        YearMonth month = YearMonth.from(date);
        setLoading(true);
        Ui.load(() -> new DayData(
                HabitDAO.getHabitsForUser(currentUser.id(), date),
                HabitDAO.getMonthlyCompletionCounts(currentUser.id(), month)), data -> {
            currentYearMonth = month;
            selectedDate = date;
            habits = data.habits();
            monthlyStats = data.monthlyStats();
            setLoading(false);
            updateMonthLabel();
            updateCalendarUI();
            updateHabitListUI();
            updateStats();
        }, error -> showLoadError());
    }

    private void setLoading(boolean value) {
        loading = value;
        loadingSpinner.setVisible(value);
        habitsListContainer.setDisable(value);
    }

    private void showLoadError() {
        setLoading(false);
        Ui.showDatabaseError(habitsListContainer);
    }

    private record DayData(List<Habit> habits, Map<Integer, Integer> monthlyStats) {
    }

    private void updateCalendarUI() {
        calendarGrid.getChildren().clear();

        int totalHabits = habits.size();

        String[] daysOfWeek = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};
        for (int i = 0; i < 7; i++) {
            calendarGrid.add(Ui.label(daysOfWeek[i], "cal-head"), i, 0);
        }

        LocalDate firstOfMonth = currentYearMonth.atDay(1);
        int col = firstOfMonth.getDayOfWeek().getValue() - 1;
        int row = 1;
        LocalDate today = LocalDate.now();

        for (int day = 1; day <= currentYearMonth.lengthOfMonth(); day++) {
            LocalDate date = currentYearMonth.atDay(day);
            Button dayBtn = new Button(String.valueOf(day));
            dayBtn.getStyleClass().setAll("button", "day");
            dayBtn.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            dayBtn.setMinHeight(38);
            dayBtn.setPrefHeight(44);

            int completed = monthlyStats.getOrDefault(day, 0);
            if (date.isAfter(today)) {
                dayBtn.getStyleClass().add("future");
            } else if (totalHabits > 0) {
                dayBtn.getStyleClass().add(completed >= totalHabits ? "full" : completed == 0 ? "none" : "partial");
                dayBtn.setTooltip(Ui.tip("Выполнено " + Math.min(completed, totalHabits) + " из " + totalHabits));
            }
            if (date.equals(today)) dayBtn.getStyleClass().add("today");
            if (date.equals(selectedDate)) dayBtn.getStyleClass().add("selected");

            dayBtn.setOnAction(e -> { if (!loading) loadDate(date); });
            calendarGrid.add(dayBtn, col, row);

            col++;
            if (col > 6) { col = 0; row++; }
        }
    }

    private void saveChange(Runnable change) {
        if (loading) return;
        setLoading(true);
        Ui.load(() -> {
            change.run();
            return null;
        }, result -> loadDate(selectedDate), error -> showLoadError());
    }

    private void updateStats() {
        int total = habits.size();
        long done = habits.stream().filter(Habit::completed).count();
        int percent = total > 0 ? (int) (done * 100 / total) : 0;
        progressPercentLabel.setText(percent + "%");
        progressCountLabel.setText(done + " / " + total);
        dayProgress.setProgress(total > 0 ? (double) done / total : 0);

        int perfect = 0;
        if (total > 0) {
            LocalDate today = LocalDate.now();
            for (int d = 1; d <= currentYearMonth.lengthOfMonth(); d++) {
                if (!currentYearMonth.atDay(d).isAfter(today)
                        && monthlyStats.getOrDefault(d, 0) >= total) perfect++;
            }
        }
        perfectDaysLabel.setText(String.valueOf(perfect));
    }

    private void updateHabitListUI() {
        habitsListContainer.getChildren().clear();
        updateListTitle();

        if (habits.isEmpty()) {
            Button addBtn = Ui.ghost("Добавить привычку", Icons.PLUS);
            addBtn.setOnAction(e -> showAddHabitDialog());
            Label hint = Ui.wrap("Начните с простого: «Стакан воды утром», «10 минут чтения», «Прогулка».", "muted");
            hint.setMaxWidth(340);
            hint.setAlignment(Pos.CENTER);
            hint.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
            VBox empty = new VBox(10, Ui.skill(Icons.HABITS, "skill-green", 50), Ui.label("Пока нет привычек", "h3"), hint, addBtn);
            empty.setAlignment(Pos.CENTER);
            empty.setPadding(new Insets(26, 10, 20, 10));
            VBox.setMargin(addBtn, new Insets(6, 0, 0, 0));
            habitsListContainer.getChildren().add(empty);
            return;
        }

        for (Habit habit : habits) {
            Button check = new Button();
            check.getStyleClass().setAll("button", "check");
            check.setGraphic(Icons.of(Icons.CHECK, 15));
            Ui.fix(check, 28);
            check.setTooltip(Ui.tip("Отметить выполнение"));

            Label title = Ui.wrap(habit.title(), "habit-title");
            title.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(title, Priority.ALWAYS);

            Button deleteBtn = Ui.iconButton(Icons.TRASH, "Удалить привычку", "danger");
            deleteBtn.setOnAction(e -> handleDelete(habit));

            HBox row = new HBox(check, title, deleteBtn);
            row.getStyleClass().add("habit-row");
            if (habit.completed()) {
                check.getStyleClass().add("on");
                row.getStyleClass().add("done");
            }
            check.setOnAction(e -> saveChange(() ->
                    HabitDAO.toggleHabitCompletion(habit.id(), selectedDate, !habit.completed())));
            habitsListContainer.getChildren().add(row);
        }
    }

    private void handleDelete(Habit habit) {
        if (loading) return;
        boolean ok = Ui.confirm("Удалить привычку «" + habit.title() + "»?",
                "История отметок этой привычки тоже удалится.", "Удалить", true, MenuScene.getStage());
        if (!ok) return;
        saveChange(() -> HabitDAO.deleteHabit(habit.id()));
    }

    private void showAddHabitDialog() {
        Ui.prompt("Новая привычка", "Привычка появится в списке на каждый день.", "Название",
                        null, "Например, «10 минут чтения»", "Создать", MenuScene.getStage())
                .ifPresent(name -> saveChange(() -> HabitDAO.createHabit(currentUser.id(), name)));
    }

    private void updateMonthLabel() {
        monthYearLabel.setText(Ui.capitalize(currentYearMonth.format(DateTimeFormatter.ofPattern("LLLL yyyy", Ui.RU))));
    }

    private void updateListTitle() {
        String text = selectedDate.format(DateTimeFormatter.ofPattern("d MMMM, EEEE", Ui.RU));
        listTitleLabel.setText(selectedDate.equals(LocalDate.now()) ? "Сегодня · " + text : Ui.capitalize(text));
    }
}
