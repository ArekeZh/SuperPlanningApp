package com.example.superplanningapp.trello;

import com.example.superplanningapp.MenuScene;
import com.example.superplanningapp.ui.Icons;
import com.example.superplanningapp.ui.Dates;
import com.example.superplanningapp.ui.Ui;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Window;
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

/** Доска: колонки-списки с карточками задач, перетаскивание между колонками. */
public class TrelloBoardScene {

    private static final String[][] COLORS = {
            {"NONE", "Без цвета"}, {"red", "Красный"}, {"yellow", "Жёлтый"}, {"green", "Зелёный"}
    };

    private static final DataFormat TASK_ID = new DataFormat("application/x-superplanning-task");
    private final Board board;
    private final int userId;
    private final Map<Integer, ObservableList<Card>> columnCards = new HashMap<>();
    private final Timeline refresh = new Timeline(new KeyFrame(Duration.seconds(3), event -> refreshCards()));
    private ObservableValue<Boolean> showing;
    private boolean refreshing;
    private boolean dragging;
    private final HBox lists = new HBox(16);
    private final TextField search = new TextField();
    private final List<FilteredList<Card>> cardFilters = new ArrayList<>();
    private final Label moveMessage = Ui.wrap("", "small");
    private final Button undo = Ui.ghost("Отменить", null);
    private final HBox notice = new HBox(12, moveMessage, undo);
    private boolean moving;
    private long listRequest;
    private final ProgressIndicator spinner = new ProgressIndicator();

    private TrelloBoardScene(Board board, int userId) {
        this.board = board;
        this.userId = userId;
    }

    public static Node createBoardView(Board board, int userId) {
        return new TrelloBoardScene(board, userId).build();
    }

    private Node build() {
        Button back = Ui.ghost("Все доски", Icons.ARROW_LEFT);
        back.getStyleClass().add("btn-sm");
        back.setOnAction(e -> MenuScene.openBoards());

        TextField newListField = new TextField();
        newListField.setPromptText("Название нового списка");
        newListField.setPrefWidth(240);
        Button addListBtn = Ui.primary("Добавить список", Icons.PLUS);
        newListField.setOnAction(e -> addListBtn.fire());

        HBox head = Ui.headerRow(Ui.header(null, board.getTitle(), board.getDescription()), newListField, addListBtn);

        lists.setAlignment(Pos.TOP_LEFT);
        lists.setPadding(new Insets(4, 4, 16, 4));

        ScrollPane scrollPane = new ScrollPane(lists);
        scrollPane.setFitToHeight(true);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        Ui.fix(spinner, 40);

        StackPane centre = new StackPane(scrollPane, spinner);
        VBox.setVgrow(centre, Priority.ALWAYS);

        search.setPromptText("Поиск по названию задачи");
        search.setAccessibleText("Поиск по названию задачи");
        search.setPrefWidth(320);
        Button clear = Ui.iconButton(Icons.X, "Очистить поиск");
        clear.disableProperty().bind(search.textProperty().isEmpty());
        clear.setOnAction(event -> search.clear());
        HBox searchRow = new HBox(6, search, clear);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        search.textProperty().addListener((obs, old, text) ->
                cardFilters.forEach(cards -> cards.setPredicate(card -> matches(card, text))));

        notice.setAlignment(Pos.CENTER_LEFT);
        notice.getStyleClass().addAll("platform", "move-notice");
        notice.managedProperty().bind(notice.visibleProperty());
        notice.setVisible(false);
        undo.managedProperty().bind(undo.visibleProperty());

        VBox root = new VBox(16, back, head, searchRow, centre, notice);
        root.setPadding(new Insets(28, 52, 28, 52));
        refresh.setCycleCount(Timeline.INDEFINITE);
        showing = root.sceneProperty().flatMap(Scene::windowProperty)
                .flatMap(Window::showingProperty).orElse(false);
        showing.subscribe(visible -> {
            if (visible) {
                reloadLists();
                refresh.play();
            } else {
                refresh.stop();
                listRequest++;
            }
        });

        addListBtn.setOnAction(e -> {
            String title = newListField.getText().trim();
            if (title.isEmpty()) {
                newListField.requestFocus();
                return;
            }
            Ui.databaseAction(lists, () -> TrelloDAO.createList(title, board.getId()), () -> {
                newListField.clear();
                reloadLists();
            });
        });

        return root;
    }

    private void reloadLists() {
        long request = ++listRequest;
        spinner.setVisible(true);
        Ui.load(() -> TrelloDAO.getListsByBoard(board.getId()), columns -> {
            if (request != listRequest) return;
            spinner.setVisible(false);
            lists.getChildren().clear();
            cardFilters.clear();
            columnCards.clear();
            if (columns.isEmpty()) {
                VBox empty = new VBox(8, Ui.label("Списков пока нет", "h3"),
                        Ui.wrap("Создайте список, чтобы добавить в него задачи", "muted"));
                empty.getStyleClass().add("platform");
                empty.setPrefWidth(360);
                empty.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
                lists.getChildren().add(empty);
                return;
            }
            for (TrelloList list : columns) lists.getChildren().add(createListColumn(list));
            refreshCards();
        }, error -> {
            if (request != listRequest) return;
            spinner.setVisible(false);
            Ui.showDatabaseError(lists);
        });
    }

    private void refreshCards() {
        if (!showing.getValue() || refreshing || moving || dragging || spinner.isVisible()) return;
        long request = listRequest;
        refreshing = true;
        Ui.load(() -> TrelloDAO.getBoardCards(board.getId(), userId).stream()
                .collect(Collectors.groupingBy(Card::getListId)), cards -> {
            refreshing = false;
            if (request != listRequest || dragging || moving) return;
            if (!columnCards.keySet().containsAll(cards.keySet())) {
                reloadLists();
                return;
            }
            columnCards.forEach((id, source) -> {
                List<Card> updated = cards.getOrDefault(id, List.of());
                if (!source.equals(updated)) source.setAll(updated);
            });
        }, error -> refreshing = false);
    }

    private void changeBoard(Runnable change) {
        Ui.databaseAction(lists, change, this::reloadLists);
    }

    private static String colorClass(String color) {
        return "red".equals(color) || "yellow".equals(color) || "green".equals(color) ? color : null;
    }

    private VBox createListColumn(TrelloList list) {
        VBox column = new VBox();
        column.getStyleClass().add("list-col");
        Ui.addClasses(column, colorClass(list.getColor()));
        column.setMinWidth(300);
        column.setPrefWidth(300);
        column.setMaxWidth(300);
        column.setMaxHeight(Double.MAX_VALUE);

        // Заголовок колонки
        Label count = Ui.label("0", "chip");
        MenuButton menuBtn = new MenuButton();
        menuBtn.getStyleClass().add("plain");
        menuBtn.setGraphic(Icons.of(Icons.MORE, 18));

        MenuItem editItem = new MenuItem("Переименовать");
        editItem.setGraphic(Icons.of(Icons.PENCIL, 14));
        editItem.setOnAction(e -> showEditListDialog(list));
        MenuItem colorItem = new MenuItem("Изменить цвет");
        colorItem.setGraphic(Icons.of(Icons.SPARKLES, 14));
        colorItem.setOnAction(e -> showColorDialog(list));
        MenuItem deleteItem = new MenuItem("Удалить список");
        deleteItem.setGraphic(Icons.of(Icons.TRASH, 14));
        deleteItem.getStyleClass().add("danger");
        deleteItem.setOnAction(e -> {
            if (!Ui.confirm("Удалить список «" + list.getTitle() + "»?", "Все карточки в нём тоже удалятся.",
                    "Удалить", true, MenuScene.getStage())) return;
            changeBoard(() -> TrelloDAO.deleteList(list.getId()));
        });
        menuBtn.getItems().addAll(editItem, colorItem, deleteItem);

        Label title = Ui.label(list.getTitle(), "list-title");
        title.setMinWidth(0);
        HBox header = new HBox(9, Ui.dot(10, "list-dot", colorClass(list.getColor())), title, count, Ui.hgrow(), menuBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(0, 0, 0, 4));

        // Карточки
        VBox cardsContainer = new VBox(8);
        cardsContainer.setPadding(new Insets(2, 2, 6, 2));
        ScrollPane cardsScroll = new ScrollPane(cardsContainer);
        cardsScroll.setFitToWidth(true);
        cardsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(cardsScroll, Priority.ALWAYS);
        var source = FXCollections.<Card>observableArrayList();
        columnCards.put(list.getId(), source);
        FilteredList<Card> filtered = new FilteredList<>(source, card -> matches(card, search.getText()));
        cardFilters.add(filtered);
        Runnable render = () -> {
            count.setText(String.valueOf(filtered.size()));
            cardsContainer.getChildren().setAll(filtered.stream().map(this::createCardBox).toList());
            if (filtered.isEmpty()) {
                String text = source.isEmpty() ? "В списке пока нет задач" : "Совпадений нет";
                cardsContainer.getChildren().add(Ui.wrap(text, "muted", "small"));
            }
        };
        filtered.addListener((ListChangeListener<Card>) change -> render.run());
        render.run();

        // Добавление карточки: кнопка раскрывается в форму
        Button addToggle = Ui.ghost("Добавить карточку", Icons.PLUS);
        addToggle.getStyleClass().add("btn-sm");
        addToggle.setMaxWidth(Double.MAX_VALUE);

        TextField cardTitleField = new TextField();
        cardTitleField.setPromptText("Название задачи");
        TextArea cardDescField = new TextArea();
        cardDescField.setPromptText("Описание (необязательно)");
        cardDescField.setPrefRowCount(2);
        cardDescField.setWrapText(true);
        Button addCardBtn = Ui.primary("Добавить", null);
        addCardBtn.getStyleClass().add("btn-sm");
        Button cancelBtn = Ui.iconButton(Icons.X, "Отмена");
        HBox formButtons = new HBox(6, addCardBtn, cancelBtn);
        formButtons.setAlignment(Pos.CENTER_LEFT);
        DatePicker dueDate = deadlinePicker(null);
        VBox form = new VBox(8, cardTitleField, cardDescField, deadlineField(dueDate), formButtons);

        VBox addSection = new VBox(addToggle);
        addToggle.setOnAction(e -> {
            addSection.getChildren().setAll(form);
            cardTitleField.requestFocus();
        });
        cancelBtn.setOnAction(e -> {
            cardTitleField.clear();
            cardDescField.clear();
            dueDate.setValue(null);
            addSection.getChildren().setAll(addToggle);
        });
        Runnable addCard = () -> {
            if (addCardBtn.isDisabled()) return;
            String t = cardTitleField.getText().trim();
            if (t.isEmpty()) return;
            String d = cardDescField.getText().trim();
            LocalDate date = dueDate.getValue();
            addCardBtn.setDisable(true);
            Ui.load(() -> TrelloDAO.createCard(t, d, list.getId(), date), saved -> {
                addCardBtn.setDisable(false);
                cardTitleField.clear();
                cardDescField.clear();
                cardTitleField.requestFocus();
                dueDate.setValue(null);
                refreshCards();
            }, error -> {
                addCardBtn.setDisable(false);
                Ui.showDatabaseError(column);
            });
        };
        addCardBtn.setOnAction(e -> addCard.run());
        cardTitleField.setOnAction(e -> addCard.run());

        column.setSpacing(12);
        column.getChildren().addAll(header, cardsScroll, addSection);
        setupDragAndDrop(column, list.getId());
        return column;
    }

    private static boolean matches(Card card, String search) {
        return card.getTitle().toLowerCase(Ui.RU).contains(search.strip().toLowerCase(Ui.RU));
    }

    private static DatePicker deadlinePicker(LocalDate date) {
        DatePicker picker = new DatePicker(date);
        picker.setEditable(false);
        picker.setPromptText("Без срока");
        picker.setAccessibleText("Срок выполнения");
        return picker;
    }

    private static VBox deadlineField(DatePicker picker) {
        Button clear = Ui.iconButton(Icons.X, "Убрать срок");
        clear.disableProperty().bind(picker.valueProperty().isNull());
        clear.setOnAction(event -> picker.setValue(null));
        return new VBox(4, Ui.label("Срок выполнения", "small"), new HBox(6, picker, clear));
    }

    private VBox createCardBox(Card card) {
        Label titleLabel = Ui.wrap(card.getTitle(), "task-title");
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titleLabel, Priority.ALWAYS);

        Button deleteBtn = Ui.iconButton(Icons.X, "Удалить задачу", "danger");
        deleteBtn.setGraphic(Icons.of(Icons.X, 14));
        deleteBtn.setStyle("-fx-padding: 3; -fx-background-radius: 8;"); // компактно, чтобы не раздувать строку

        Button deadline = Ui.iconButton(Icons.CALENDAR, "Изменить срок");
        deadline.setOnAction(event -> {
            DatePicker picker = deadlinePicker(card.getDueDate());
            if (Ui.form("Срок выполнения", "Сохранить", deadlineField(picker), null, picker, MenuScene.getStage())) {
                LocalDate date = picker.getValue();
                changeBoard(() -> TrelloDAO.setDueDate(card.getId(), date));
            }
        });
        HBox titleRow = new HBox(6, titleLabel, deadline, deleteBtn);
        titleRow.setAlignment(Pos.TOP_LEFT);

        VBox cardBox = new VBox(titleRow);
        cardBox.getStyleClass().add("task-card");
        cardBox.setUserData(card);
        if (card.getDescription() != null && !card.getDescription().isBlank()) {
            cardBox.getChildren().add(Ui.wrap(card.getDescription(), "task-desc"));
        }

        if (card.getDueDate() != null) {
            LocalDate today = LocalDate.now();
            cardBox.getChildren().add(Ui.label(Dates.deadline(card.getDueDate(), today),
                    "chip", card.getDueDate().isBefore(today) ? "bad" : null));
        }

        deleteBtn.setOnAction(e -> changeBoard(() -> TrelloDAO.deleteCard(card.getId())));

        cardBox.setOnDragDetected(event -> {
            Dragboard db = cardBox.startDragAndDrop(TransferMode.MOVE);
            dragging = true;
            ClipboardContent content = new ClipboardContent();
            content.put(TASK_ID, card.getId());
            db.setContent(content);
            SnapshotParameters params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            db.setDragView(cardBox.snapshot(params, null));
            event.consume();
        });

        cardBox.setOnDragDone(event -> dragging = false);
        return cardBox;
    }

    private void setupDragAndDrop(VBox column, int listId) {
        column.setOnDragOver(event -> {
            if (!moving && event.getGestureSource() instanceof Node source && source.getUserData() instanceof Card card
                    && card.getListId() != listId && event.getDragboard().hasContent(TASK_ID)) {
                event.acceptTransferModes(TransferMode.MOVE);
            }
            event.consume();
        });
        column.setOnDragEntered(event -> {
            if (event.getDragboard().hasContent(TASK_ID)) column.getStyleClass().add("drop");
        });
        column.setOnDragExited(event -> column.getStyleClass().removeAll("drop"));
        column.setOnDragDropped(event -> {
            column.getStyleClass().removeAll("drop");
            Object payload = event.getDragboard().getContent(TASK_ID);
            boolean accepted = !moving && payload instanceof Integer
                    && event.getGestureSource() instanceof Node source && source.getUserData() instanceof Card card
                    && card.getListId() != listId;
            if (accepted) {
                Card card = (Card) ((Node) event.getGestureSource()).getUserData();
                move(card.getId(), card.getListId(), listId, false);
            }
            event.setDropCompleted(accepted);
            event.consume();
        });
    }

    private void move(int cardId, int from, int to, boolean reverting) {
        if (moving) return;
        moving = true;
        undo.setDisable(true);
        Ui.load(() -> TrelloDAO.moveCard(cardId, from, to), changed -> {
            moving = false;
            undo.setDisable(false);
            undo.setVisible(changed && !reverting);
            undo.setOnAction(event -> move(cardId, to, from, true));
            moveMessage.setText(!changed ? "Место карточки уже изменилось"
                    : reverting ? "Перемещение отменено" : "Карточка перемещена");
            notice.setVisible(true);
            reloadLists();
        }, error -> {
            moving = false;
            undo.setDisable(false);
            Ui.showDatabaseError(lists);
        });
    }

    private void showEditListDialog(TrelloList list) {
        Ui.prompt("Переименовать список", null, "Название", list.getTitle(), "Название списка", "Сохранить",
                        MenuScene.getStage())
                .ifPresent(name -> changeBoard(() -> TrelloDAO.renameList(list.getId(), name)));
    }

    private void showColorDialog(TrelloList list) {
        ToggleButton[] swatches = new ToggleButton[COLORS.length];
        for (int i = 0; i < COLORS.length; i++) {
            ToggleButton b = new ToggleButton(COLORS[i][1]);
            b.getStyleClass().setAll("toggle-button", "swatch");
            b.setUserData(COLORS[i][0]);
            b.setGraphic(Ui.dot(12, "list-dot", COLORS[i][0].equals("NONE") ? "none" : COLORS[i][0]));
            swatches[i] = b;
        }
        Ui.segmented(swatches);
        String current = colorClass(list.getColor());
        for (ToggleButton b : swatches) {
            if ((current == null && "NONE".equals(b.getUserData())) || b.getUserData().equals(current)) b.setSelected(true);
        }

        FlowPane box = new FlowPane(8, 8, swatches);
        VBox content = new VBox(box);

        if (!Ui.form("Цвет списка «" + list.getTitle() + "»", "Применить", content, null, null, MenuScene.getStage())) return;

        ToggleButton selected = null;
        for (ToggleButton b : swatches) if (b.isSelected()) selected = b;
        if (selected == null) return;
        String chosen = (String) selected.getUserData();
        String colorToSave = "NONE".equals(chosen) ? null : chosen;

        changeBoard(() -> TrelloDAO.recolorList(list.getId(), colorToSave));
    }
}
