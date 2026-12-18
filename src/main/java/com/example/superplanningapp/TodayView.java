package com.example.superplanningapp;

import com.example.superplanningapp.habits.Habit;
import com.example.superplanningapp.habits.HabitDAO;
import com.example.superplanningapp.trello.TrelloDAO;
import com.example.superplanningapp.ui.Dates;
import com.example.superplanningapp.ui.Icons;
import com.example.superplanningapp.ui.Ui;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;

final class TodayView extends VBox {
    private final int userId;
    private final LocalDate date = LocalDate.now();
    private final VBox habits = new VBox(8);
    private final VBox tasks = new VBox(8);

    TodayView(int userId) {
        super(13);
        this.userId = userId;
        getStyleClass().add("platform");
        getChildren().addAll(Ui.label("Сегодня", "h2"), habits, tasks);
        loadHabits();
        tasks.getChildren().setAll(Ui.label("Загружаем задачи…", "muted"));
        Ui.load(() -> TrelloDAO.getDueTasks(userId, date), this::showTasks,
                error -> tasks.getChildren().setAll(Ui.label("Не удалось загрузить сроки задач", "err")));
    }

    private void loadHabits() {
        habits.getChildren().setAll(Ui.label("Загружаем привычки…", "muted"));
        Ui.load(() -> HabitDAO.getHabitsForUser(userId, date), this::showHabits,
                error -> habits.getChildren().setAll(Ui.label("Не удалось загрузить привычки", "err")));
    }

    private void showHabits(List<Habit> all) {
        habits.getChildren().setAll(Ui.label("Привычки", "h3"));
        if (all.isEmpty()) {
            Button add = Ui.ghost("Открыть трекер привычек", Icons.ARROW_RIGHT);
            add.setOnAction(event -> MenuScene.openHabits());
            habits.getChildren().addAll(Ui.label("У вас пока нет привычек", "muted"), add);
            return;
        }
        List<Habit> pending = all.stream().filter(habit -> !habit.completed()).toList();
        if (pending.isEmpty()) {
            habits.getChildren().add(Ui.label("С привычками на сегодня всё", "muted"));
            return;
        }
        for (Habit habit : pending) {
            Button done = Ui.ghost("Готово", Icons.CHECK);
            done.setAccessibleText("Отметить привычку: " + habit.title());
            HBox row = new HBox(10, Ui.wrap(habit.title()), Ui.hgrow(), done);
            row.setAlignment(Pos.CENTER_LEFT);
            done.setOnAction(event -> {
                habits.setDisable(true);
                Ui.load(() -> {
                    HabitDAO.toggleHabitCompletion(habit.id(), date, true);
                    return HabitDAO.getHabitsForUser(userId, date);
                }, updated -> {
                    habits.setDisable(false);
                    showHabits(updated);
                }, error -> {
                    habits.setDisable(false);
                    Ui.showDatabaseError(habits);
                });
            });
            habits.getChildren().add(row);
        }
    }

    private void showTasks(List<TrelloDAO.DueTask> due) {
        tasks.getChildren().setAll(Ui.label("Задачи к сроку", "h3"));
        if (due.isEmpty()) {
            tasks.getChildren().add(Ui.label("На сегодня задач по сроку нет", "muted"));
            return;
        }
        for (TrelloDAO.DueTask task : due) {
            var card = task.card();
            Button board = Ui.link(task.board().getTitle());
            board.setAccessibleText("Открыть доску: " + task.board().getTitle());
            board.setOnAction(event -> MenuScene.openBoard(task.board()));
            HBox row = new HBox(10, Ui.wrap(card.getTitle()),
                    Ui.label(Dates.deadline(card.getDueDate(), date), "small",
                            card.getDueDate().isBefore(date) ? "err" : "muted"), Ui.hgrow(), board);
            row.setAlignment(Pos.CENTER_LEFT);
            tasks.getChildren().add(row);
        }
    }
}
