package com.example.superplanningapp.trello;

import com.example.superplanningapp.MenuScene;
import com.example.superplanningapp.ui.Icons;
import com.example.superplanningapp.ui.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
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

/** Доска: колонки-списки с карточками задач, перетаскивание между колонками. */
public class TrelloBoardScene {

    private static final String[][] COLORS = {
            {"NONE", "Без цвета"}, {"red", "Красный"}, {"yellow", "Жёлтый"}, {"green", "Зелёный"}
    };

    private static final DataFormat TASK_ID = new DataFormat("application/x-superplanning-task");
    private final Board board;
    private final HBox lists = new HBox(16);
    private long listRequest;
    private final ProgressIndicator spinner = new ProgressIndicator();

    private TrelloBoardScene(Board board) {
        this.board = board;
    }

    public static Node createBoardView(Board board) {
        return new TrelloBoardScene(board).build();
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

        VBox root = new VBox(20, back, head, centre);
        root.setPadding(new Insets(28, 52, 28, 52));
        reloadLists();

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
        }, error -> {
            if (request != listRequest) return;
            spinner.setVisible(false);
            Ui.showDatabaseError(lists);
        });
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
        loadCardsForColumn(cardsContainer, list.getId(), count);

        // Добавление карточки: кнопка раскрывается в форму
        Button addToggle = Ui.ghost("Добавить задачу", Icons.PLUS);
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
        VBox form = new VBox(8, cardTitleField, cardDescField, formButtons);

        VBox addSection = new VBox(addToggle);
        addToggle.setOnAction(e -> {
            addSection.getChildren().setAll(form);
            cardTitleField.requestFocus();
        });
        cancelBtn.setOnAction(e -> {
            cardTitleField.clear();
            cardDescField.clear();
            addSection.getChildren().setAll(addToggle);
        });
        Runnable addCard = () -> {
            String t = cardTitleField.getText().trim();
            if (t.isEmpty()) return;
            String d = cardDescField.getText().trim();
            Ui.databaseAction(column, () -> TrelloDAO.createCard(t, d, list.getId()), () -> {
                cardTitleField.clear();
                cardDescField.clear();
                cardTitleField.requestFocus();
                loadCardsForColumn(cardsContainer, list.getId(), count);
            });
        };
        addCardBtn.setOnAction(e -> addCard.run());
        cardTitleField.setOnAction(e -> addCard.run());

        column.setSpacing(12);
        column.getChildren().addAll(header, cardsScroll, addSection);
        setupDragAndDrop(column, list.getId());
        return column;
    }

    private void loadCardsForColumn(VBox container, int listId, Label count) {
        Ui.load(() -> TrelloDAO.getCardsByList(listId), cards -> {
            count.setText(String.valueOf(cards.size()));
            container.getChildren().setAll(cards.stream().map(this::createCardBox).toList());
        }, error -> {
            count.setText("—");
            container.getChildren().setAll(Ui.wrap("Не удалось загрузить задачи", "err"));
        });
    }

    private VBox createCardBox(Card card) {
        Label titleLabel = Ui.wrap(card.getTitle(), "task-title");
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titleLabel, Priority.ALWAYS);

        Button deleteBtn = Ui.iconButton(Icons.X, "Удалить задачу", "danger");
        deleteBtn.setGraphic(Icons.of(Icons.X, 14));
        deleteBtn.setStyle("-fx-padding: 3; -fx-background-radius: 8;"); // компактно, чтобы не раздувать строку

        HBox titleRow = new HBox(6, titleLabel, deleteBtn);
        titleRow.setAlignment(Pos.TOP_LEFT);

        VBox cardBox = new VBox(titleRow);
        cardBox.getStyleClass().add("task-card");
        cardBox.setUserData(card);
        if (card.getDescription() != null && !card.getDescription().isBlank()) {
            cardBox.getChildren().add(Ui.wrap(card.getDescription(), "task-desc"));
        }

        deleteBtn.setOnAction(e -> changeBoard(() -> TrelloDAO.deleteCard(card.getId())));

        cardBox.setOnDragDetected(event -> {
            Dragboard db = cardBox.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent content = new ClipboardContent();
            content.put(TASK_ID, card.getId());
            db.setContent(content);
            SnapshotParameters params = new SnapshotParameters();
            params.setFill(Color.TRANSPARENT);
            db.setDragView(cardBox.snapshot(params, null));
            event.consume();
        });

        return cardBox;
    }

    private void setupDragAndDrop(VBox column, int listId) {
        column.setOnDragOver(event -> {
            if (event.getDragboard().hasContent(TASK_ID)) event.acceptTransferModes(TransferMode.MOVE);
            event.consume();
        });
        column.setOnDragEntered(event -> {
            if (event.getDragboard().hasContent(TASK_ID)) column.getStyleClass().add("drop");
        });
        column.setOnDragExited(event -> column.getStyleClass().removeAll("drop"));
        column.setOnDragDropped(event -> {
            column.getStyleClass().removeAll("drop");
            Object payload = event.getDragboard().getContent(TASK_ID);
            if (payload instanceof Integer cardId) {
                changeBoard(() -> TrelloDAO.moveCard(cardId, listId));
            }
            event.setDropCompleted(payload instanceof Integer);
            event.consume();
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
