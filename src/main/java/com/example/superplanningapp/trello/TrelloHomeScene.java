package com.example.superplanningapp.trello;

import com.example.superplanningapp.MenuScene;
import com.example.superplanningapp.account.User;
import com.example.superplanningapp.account.UserDAO;
import com.example.superplanningapp.ui.Icons;
import com.example.superplanningapp.ui.Theme;
import com.example.superplanningapp.ui.Ui;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Popup;
import javafx.stage.Stage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Список досок пользователя, приглашения и уведомления. */
public class TrelloHomeScene {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM HH:mm");

    private Label notificationBadge;
    private FlowPane currentGrid;
    private ProgressIndicator currentSpinner;
    private final User currentUser;
    private long boardRequest;

    private TrelloHomeScene(User user) {
        currentUser = user;
    }

    public static Node createTrelloHomeView(User user) {
        return new TrelloHomeScene(user).build();
    }

    private Node build() {
        User user = currentUser;

        Button notificationBtn = Ui.ghost("Уведомления", Icons.BELL);
        notificationBadge = Ui.label("0", "badge");
        notificationBadge.setVisible(false);
        notificationBadge.setMouseTransparent(true);
        StackPane notificationWrap = new StackPane(notificationBtn, notificationBadge);
        StackPane.setAlignment(notificationBadge, Pos.TOP_RIGHT);
        notificationBadge.setTranslateX(4);
        notificationBadge.setTranslateY(-5);

        Button createBtn = Ui.primary("Создать доску", Icons.PLUS);

        HBox head = Ui.headerRow(Ui.header(null, "Мои доски", null), notificationWrap, createBtn);

        FlowPane grid = new FlowPane(18, 18);
        grid.setAlignment(Pos.TOP_LEFT);
        ProgressIndicator spinner = new ProgressIndicator();
        Ui.fix(spinner, 34);
        StackPane gridHost = new StackPane(grid, spinner);
        StackPane.setAlignment(spinner, Pos.TOP_CENTER);
        currentGrid = grid;
        currentSpinner = spinner;

        notificationBtn.setOnAction(e -> showNotificationsDialog(user));
        createBtn.setOnAction(e -> showCreateBoardDialog(user));

        refreshBoardsAsync();
        checkNotificationsAsync(user.id());
        return Ui.page(head, gridHost);
    }

    // ------------------------------------------------------------- boards

    private void refreshBoardsAsync() {
        long request = ++boardRequest;
        currentSpinner.setVisible(true);
        Ui.load(() -> TrelloDAO.getAllBoards(currentUser.id()), boards -> {
            if (request != boardRequest) return;
            currentSpinner.setVisible(false);
            if (boards.isEmpty()) {
                currentGrid.getChildren().setAll(emptyState(currentUser));
            } else {
                currentGrid.getChildren().setAll(boards.stream()
                        .map(board -> createBoardCard(board, currentUser)).toList());
            }
        }, error -> {
            if (request != boardRequest) return;
            currentSpinner.setVisible(false);
            currentGrid.getChildren().setAll(Ui.wrap("Не удалось загрузить доски", "err"));
        });
    }

    private void changeBoard(Runnable change) {
        Ui.databaseAction(currentGrid, change, this::refreshBoardsAsync);
    }

    private VBox emptyState(User user) {
        Button create = Ui.primary("Создать первую доску", Icons.PLUS);
        create.setOnAction(e -> showCreateBoardDialog(user));
        Label hint = Ui.wrap("Создайте первую доску или примите приглашение от друга — оно появится в уведомлениях.", "muted");
        hint.setMaxWidth(380);
        VBox empty = new VBox(12, Ui.skill(Icons.KANBAN, "skill-sky", 52), Ui.label("Пока нет досок", "h3"), hint, create);
        empty.getStyleClass().add("platform");
        empty.setPrefWidth(520);
        empty.setPadding(new Insets(32));
        VBox.setMargin(create, new Insets(6, 0, 0, 0));
        return empty;
    }

    private VBox createBoardCard(Board board, User user) {
        boolean isOwner = board.getUserId() == user.id();

        StackPane tile = Ui.skill(Icons.KANBAN, "skill-sky", 42);
        Label role = Ui.label(isOwner ? "Владелец" : "Участник", "chip", isOwner ? "accent" : null);
        HBox top = new HBox(10, tile, Ui.hgrow(), role);
        top.setAlignment(Pos.CENTER_LEFT);

        Label title = Ui.wrap(board.getTitle(), "board-title");
        String descText = board.getDescription() != null && !board.getDescription().isBlank()
                ? board.getDescription() : "Без описания";
        Label desc = Ui.wrap(descText, "board-desc");
        desc.setMaxHeight(38);
        desc.setMinHeight(Region.USE_COMPUTED_SIZE);

        VBox members = new VBox(6);

        Label date = Ui.label(board.getCreatedAt() == null ? "" : board.getCreatedAt().format(DATE), "mono");
        HBox actions = new HBox(2);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (isOwner) {
            Button edit = Ui.iconButton(Icons.PENCIL, "Редактировать");
            edit.setOnAction(e -> showEditBoardDialog(board));
            Button invite = Ui.iconButton(Icons.USER_PLUS, "Пригласить участника");
            invite.setOnAction(e -> showInviteDialog(user, board));
            Button delete = Ui.iconButton(Icons.TRASH, "Удалить доску", "danger");
            delete.setOnAction(e -> showDeleteConfirmation(board));
            actions.getChildren().addAll(edit, invite, delete);
        } else {
            Button leave = Ui.iconButton(Icons.LOGOUT, "Покинуть доску", "danger");
            leave.setOnAction(e -> showLeaveConfirmation(board, user));
            actions.getChildren().add(leave);
        }
        HBox footer = new HBox(8, date, Ui.hgrow(), actions);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(10, top, title, desc, members, Ui.vgrow(), new Separator(), footer);
        card.getStyleClass().add("board-card");
        card.setPrefWidth(300);
        card.setMinHeight(250);

        Ui.load(() -> new BoardPeople(isOwner ? null : UserDAO.getUserById(board.getUserId()),
                TrelloDAO.getBoardMembers(board.getId())), people -> {
            User owner = people.owner();
            List<User> list = people.members();

            if (!isOwner && owner != null) {
                StackPane avatar = Ui.avatar(owner, 26);
                avatar.getStyleClass().addAll("avatar-ring", "interactive");
                avatar.setOnMouseClicked(e -> showUserInfoPopup(owner, avatar));
                HBox ownerBox = new HBox(8, Ui.label("Владелец", "mono"), avatar, Ui.label(owner.displayName(), "small", "muted"));
                ownerBox.setAlignment(Pos.CENTER_LEFT);
                members.getChildren().add(ownerBox);
            }
            if (!list.isEmpty()) {
                HBox stack = new HBox(-8);
                for (int i = 0; i < Math.min(list.size(), 4); i++) {
                    StackPane a = Ui.avatar(list.get(i), 26);
                    a.getStyleClass().add("avatar-ring");
                    stack.getChildren().add(a);
                }
                if (list.size() > 4) stack.getChildren().add(Ui.label("+" + (list.size() - 4), "chip"));
                stack.getStyleClass().add("interactive");
                stack.setOnMouseClicked(e -> showMembersDialog(list, user, board));
                HBox membersBox = new HBox(8, Ui.label("Участники", "mono"), stack);
                membersBox.setAlignment(Pos.CENTER_LEFT);
                membersBox.setStyle("-fx-cursor: hand;");
                members.getChildren().add(membersBox);
            }
        }, error -> members.getChildren().setAll(Ui.wrap("Не удалось загрузить участников", "err")));

        card.setAccessibleRole(AccessibleRole.BUTTON);
        card.setAccessibleText(board.getTitle());
        card.setFocusTraversable(true);
        card.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && !Ui.isInteractive(e.getTarget(), card)) {
                MenuScene.openBoard(board);
            }
        });
        card.setOnKeyPressed(e -> {
            if (e.getTarget() == card && (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE)) {
                MenuScene.openBoard(board);
                e.consume();
            }
        });
        return card;
    }

    // ---------------------------------------------------- board dialogs

    private record BoardPeople(User owner, List<User> members) {
    }

    private record BoardDraft(String title, String description) {
    }

    private void showCreateBoardDialog(User user) {
        boardForm("Новая доска", "Создать", "", "").ifPresent(draft ->
                changeBoard(() -> TrelloDAO.createBoard(draft.title(), draft.description(), user.id())));
    }

    private void showEditBoardDialog(Board board) {
        boardForm("Редактировать доску", "Сохранить", board.getTitle(), board.getDescription()).ifPresent(draft ->
                changeBoard(() -> TrelloDAO.updateBoard(board.getId(), draft.title(), draft.description())));
    }

    private Optional<BoardDraft> boardForm(String header, String okText, String title0, String desc0) {
        TextField title = new TextField(title0);
        title.setPromptText("Например, «Курсовой проект»");
        TextArea desc = new TextArea(desc0 == null ? "" : desc0);
        desc.setPromptText("Коротко: о чём эта доска");
        desc.setPrefRowCount(3);
        desc.setWrapText(true);
        VBox form = new VBox(14, Ui.field("Название", title, null), Ui.field("Описание", desc, "Необязательно"));
        boolean ok = Ui.form(header, okText, form,
                Bindings.createBooleanBinding(() -> title.getText().trim().isEmpty(), title.textProperty()),
                title, MenuScene.getStage());
        return ok ? Optional.of(new BoardDraft(title.getText().trim(), desc.getText().trim()))
                : Optional.empty();
    }

    private void showDeleteConfirmation(Board board) {
        if (!Ui.confirm("Удалить доску «" + board.getTitle() + "»?",
                "Списки, карточки и приглашения этой доски удалятся без возможности восстановления.",
                "Удалить", true, MenuScene.getStage())) return;
        changeBoard(() -> TrelloDAO.deleteBoard(board.getId()));
    }

    private void showLeaveConfirmation(Board board, User user) {
        if (!Ui.confirm("Покинуть доску «" + board.getTitle() + "»?",
                "Владелец получит уведомление. Вернуться можно будет только по новому приглашению.",
                "Покинуть", true, MenuScene.getStage())) return;
        changeBoard(() -> TrelloDAO.leaveBoard(board.getId(), user.id(), user.displayName()));
    }

    // ---------------------------------------------------------- people

    private void showUserInfoPopup(User u, Node anchor) {
        VBox content = new VBox(12);
        content.getStyleClass().addAll("popup-card", "themed");
        content.setAlignment(Pos.TOP_CENTER);
        content.setPrefWidth(260);
        Theme.apply(content);

        VBox who = new VBox(3, Ui.label(u.displayName(), "h3"), Ui.label("@" + u.username(), "mono"));
        who.setAlignment(Pos.CENTER);
        content.getChildren().addAll(Ui.avatar(u, 64), who, new Separator());

        VBox details = new VBox(8);
        if (u.email() != null) details.getChildren().add(infoLine(Icons.MAIL, u.email()));
        if (u.phone() != null && !u.phone().isBlank()) details.getChildren().add(infoLine(Icons.PHONE, u.phone()));
        if (u.birthday() != null && !u.birthday().isBlank()) details.getChildren().add(infoLine(Icons.CALENDAR, u.birthday()));
        content.getChildren().add(details);

        Popup popup = new Popup();
        popup.getContent().add(content);
        popup.setAutoHide(true);
        Point2D p = anchor.localToScreen(0, 0);
        popup.show(anchor, p.getX() + anchor.getBoundsInLocal().getWidth() + 8, p.getY() - 10);
    }

    private HBox infoLine(String icon, String text) {
        HBox line = new HBox(10, Icons.of(icon, 16), Ui.label(text, "muted"));
        line.setAlignment(Pos.CENTER_LEFT);
        return line;
    }

    private void showMembersDialog(List<User> users, User me, Board board) {
        Stage dialog = modal("Участники доски");
        boolean isOwner = me.id() == board.getUserId();

        VBox list = new VBox(8);
        for (User u : users) {
            String name = u.displayName() + (u.id() == me.id() ? " (вы)" : "");
            VBox text = new VBox(1, Ui.label(name, "semi"), Ui.label(u.email(), "muted", "small"));
            HBox row = new HBox(12, Ui.avatar(u, 36), text, Ui.hgrow());
            row.getStyleClass().addAll("row", "static");
            row.setPadding(new Insets(10, 10, 10, 12));
            if (isOwner && u.id() != me.id()) {
                Button remove = Ui.iconButton(Icons.TRASH, "Исключить из доски", "danger");
                remove.setOnAction(e -> Ui.databaseAction(list,
                        () -> TrelloDAO.removeBoardMember(board.getId(), u.id()), () -> {
                            list.getChildren().remove(row);
                            refreshBoardsAsync();
                        }));
                row.getChildren().add(remove);
            }
            if (u.id() != me.id()) row.setOnMouseClicked(e -> {
                if (!Ui.isInteractive(e.getTarget(), row)) showUserInfoPopup(u, row);
            });
            list.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        VBox root = new VBox(16, new VBox(4, Ui.label("Участники", "h2"),
                Ui.label("Доска «" + board.getTitle() + "» · " + users.size() + " чел.", "muted")), scroll);
        root.getStyleClass().add("dialog-root");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        dialog.setScene(Theme.scene(root, 420, 420));
        dialog.show();
    }

    // ---------------------------------------------------- notifications

    private void checkNotificationsAsync(int userId) {
        Ui.load(() -> TrelloDAO.getPendingInvitations(userId).size() + TrelloDAO.getUnreadNotifications(userId).size(),
                count -> {
                    notificationBadge.setText(String.valueOf(count));
                    notificationBadge.setVisible(count > 0);
                }, error -> notificationBadge.setVisible(false));
    }

    private record Item(LocalDateTime date, Function<Runnable, HBox> row) {
    }

    private void showNotificationsDialog(User user) {
        Stage dialog = modal("Центр уведомлений");

        ToggleButton incoming = Ui.seg("Входящие", Icons.INBOX);
        ToggleButton outgoing = Ui.seg("Исходящие", Icons.SEND);
        ToggleButton archive = Ui.seg("Архив", null);
        HBox tabs = Ui.segmented(incoming, outgoing, archive);
        incoming.setSelected(true);

        ToggleButton newest = Ui.seg("Сначала новые", null);
        ToggleButton oldest = Ui.seg("Старые", null);
        HBox sort = Ui.segmented(newest, oldest);
        newest.setSelected(true);

        HBox titleRow = new HBox(12, Ui.label("Уведомления", "h2"), Ui.hgrow(), sort);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        VBox list = new VBox(10);
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        BorderPane.setMargin(scroll, new Insets(18, 0, 0, 0));

        List<Item> current = new ArrayList<>();
        Runnable render = () -> {
            list.getChildren().clear();
            if (current.isEmpty()) {
                VBox empty = new VBox(10, Ui.skill(Icons.BELL, "skill-slate", 44), Ui.label("Здесь пока пусто", "muted"));
                empty.setAlignment(Pos.CENTER);
                empty.setPadding(new Insets(40));
                list.getChildren().add(empty);
                return;
            }
            Comparator<Item> byDate = Comparator.comparing(Item::date, Comparator.nullsFirst(Comparator.naturalOrder()));
            current.sort(newest.isSelected() ? byDate.reversed() : byDate);
            for (Item item : current) {
                list.getChildren().add(item.row().apply(() -> current.remove(item)));
            }
        };

        Runnable load = () -> {
            boolean showIncoming = incoming.isSelected();
            boolean showOutgoing = outgoing.isSelected();
            tabs.setDisable(true);
            list.setDisable(true);
            Ui.load(() -> noticeItems(user, list, showIncoming, showOutgoing), items -> {
                tabs.setDisable(false);
                list.setDisable(false);
                current.clear();
                current.addAll(items);
                render.run();
            }, error -> {
                tabs.setDisable(false);
                list.setDisable(false);
                current.clear();
                list.getChildren().setAll(Ui.wrap("Не удалось загрузить уведомления", "err"));
            });
        };

        for (ToggleButton t : new ToggleButton[]{incoming, outgoing, archive}) {
            t.setOnAction(e -> load.run());
        }
        newest.setOnAction(e -> render.run());
        oldest.setOnAction(e -> render.run());

        BorderPane root = new BorderPane(scroll);
        root.setTop(new VBox(16, titleRow, tabs));
        root.getStyleClass().add("dialog-root");
        dialog.setScene(Theme.scene(root, 680, 520));
        load.run();
        dialog.show();
    }

    private List<Item> noticeItems(User user, VBox list, boolean incoming, boolean outgoing) {
        int userId = user.id();
        List<Item> items = new ArrayList<>();
        if (incoming) {
            for (var invite : TrelloDAO.getPendingInvitations(userId)) {
                items.add(new Item(invite.createdAt(), forget -> incomingInviteRow(invite, user, list, forget)));
            }
            for (var note : TrelloDAO.getUnreadNotifications(userId)) {
                items.add(new Item(note.createdAt(), forget -> notificationRow(note, user, list, forget)));
            }
        } else if (outgoing) {
            for (var invite : TrelloDAO.getOutgoingInvitations(userId)) {
                items.add(new Item(invite.createdAt(), forget ->
                        inviteStatusRow(invite, "Кому: ", Icons.SEND, "skill-purple", false)));
            }
        } else {
            for (var invite : TrelloDAO.getArchivedInvitations(userId)) {
                items.add(new Item(invite.createdAt(), forget ->
                        inviteStatusRow(invite, "От: ", Icons.USER_PLUS, "skill-slate", true)));
            }
            for (var note : TrelloDAO.getReadNotifications(userId)) {
                items.add(new Item(note.createdAt(), forget -> archivedNotificationRow(note)));
            }
        }
        return items;
    }

    private HBox noticeRow(String icon, String variant, Node text, Node right) {
        HBox row = new HBox(14, Ui.skill(icon, variant, 38), text, Ui.hgrow(), right);
        row.getStyleClass().addAll("row", "static");
        HBox.setHgrow(text, Priority.SOMETIMES);
        return row;
    }

    private VBox twoLines(String first, String second) {
        VBox box = new VBox(2, Ui.wrap(first, "semi"), Ui.wrap(second, "muted", "small"));
        box.setMinWidth(0);
        return box;
    }

    private VBox rightSide(Node top, LocalDateTime when) {
        VBox box = new VBox(6, top, Ui.label(when == null ? "" : when.format(TIME), "mono"));
        box.setAlignment(Pos.CENTER_RIGHT);
        box.setMinWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private HBox incomingInviteRow(TrelloDAO.Invitation inv, User user, VBox container, Runnable forget) {
        Button accept = Ui.primary("Принять", Icons.CHECK);
        accept.getStyleClass().add("btn-sm");
        Button decline = Ui.ghost("Отклонить", null);
        decline.getStyleClass().add("btn-sm");
        HBox buttons = new HBox(6, decline, accept);
        HBox row = noticeRow(Icons.USER_PLUS, "skill-sky",
                twoLines(inv.personName() + " приглашает вас", "Доска «" + inv.boardName() + "»"),
                rightSide(buttons, inv.createdAt()));

        Runnable remove = () -> {
            forget.run();
            container.getChildren().remove(row);
            checkNotificationsAsync(user.id());
        };
        accept.setOnAction(e -> Ui.databaseAction(container,
                () -> TrelloDAO.acceptInvitation(inv.id(), user.id()), () -> {
                    remove.run();
                    refreshBoardsAsync();
                }));
        decline.setOnAction(e -> Ui.databaseAction(container,
                () -> TrelloDAO.declineInvitation(inv.id(), user.id()), remove));
        return row;
    }

    private HBox notificationRow(TrelloDAO.Notification notif, User user, VBox container, Runnable forget) {
        Button read = Ui.ghost("Прочитано", Icons.CHECK);
        read.getStyleClass().add("btn-sm");
        HBox row = noticeRow(Icons.BELL, "skill-amber", Ui.wrap(notif.message(), "semi"),
                rightSide(read, notif.createdAt()));
        read.setOnAction(e -> Ui.databaseAction(container,
                () -> TrelloDAO.markNotificationAsRead(notif.id(), user.id()), () -> {
                    forget.run();
                    container.getChildren().remove(row);
                    checkNotificationsAsync(user.id());
                }));
        return row;
    }

    private HBox inviteStatusRow(TrelloDAO.Invitation inv, String prefix, String icon, String variant, boolean faded) {
        String status = inv.status();
        Label chip = switch (status) {
            case "ACCEPTED" -> Ui.label("Принято", "chip", "ok");
            case "DECLINED" -> Ui.label("Отклонено", "chip", "bad");
            default -> Ui.label("Ожидает", "chip", "warn");
        };
        HBox row = noticeRow(icon, variant,
                twoLines(prefix + inv.personName(), "Доска «" + inv.boardName() + "»"),
                rightSide(chip, inv.createdAt()));
        if (faded) row.setOpacity(0.75);
        return row;
    }

    private HBox archivedNotificationRow(TrelloDAO.Notification notif) {
        HBox row = noticeRow(Icons.BELL, "skill-slate", Ui.wrap(notif.message(), "muted"),
                rightSide(new Region(), notif.createdAt()));
        row.setOpacity(0.75);
        return row;
    }

    // ----------------------------------------------------------- invite

    private void showInviteDialog(User sender, Board board) {
        Stage dialog = modal("Пригласить участника");

        ToggleButton byName = Ui.seg("Ник", Icons.USER);
        ToggleButton byEmail = Ui.seg("Email", Icons.MAIL);
        ToggleButton byPhone = Ui.seg("Телефон", Icons.PHONE);
        HBox tabs = Ui.segmented(byName, byEmail, byPhone);
        byName.setSelected(true);

        TextField nameField = new TextField();
        nameField.setPromptText("username пользователя");
        TextField emailField = new TextField();
        emailField.setPromptText("example@mail.com");
        TextField phoneField = Ui.phoneField();
        StackPane fields = new StackPane(nameField, emailField, phoneField);

        Runnable showField = () -> {
            nameField.setVisible(byName.isSelected());
            emailField.setVisible(byEmail.isSelected());
            phoneField.setVisible(byPhone.isSelected());
            TextField active = byName.isSelected() ? nameField : byEmail.isSelected() ? emailField : phoneField;
            Platform.runLater(active::requestFocus);
        };
        byName.setOnAction(e -> showField.run());
        byEmail.setOnAction(e -> showField.run());
        byPhone.setOnAction(e -> showField.run());
        showField.run();

        Label status = Ui.wrap("", "err");
        Ui.message(status, null, false);

        Button close = Ui.ghost("Закрыть", null);
        close.setOnAction(e -> dialog.close());
        Button send = Ui.primary("Отправить приглашение", Icons.SEND);
        send.setDefaultButton(true);
        HBox buttons = new HBox(10, Ui.hgrow(), close, send);

        send.setOnAction(e -> {
            boolean name = byName.isSelected();
            boolean email = byEmail.isSelected();
            String value = (name ? nameField : email ? emailField : phoneField).getText().trim();
            if (value.isEmpty() || (!name && !email && value.length() != 18)) {
                Ui.message(status, "Введите данные пользователя", false);
                return;
            }

            send.setDisable(true);
            Ui.message(status, "Ищем пользователя…", true);
            Ui.load(() -> {
                int id = name ? UserDAO.findUserIdByUsername(value)
                        : email ? UserDAO.findUserIdByEmail(value) : UserDAO.findUserIdByPhone(value);
                if (id == -1) return "Пользователь не найден";
                if (id == sender.id()) return "Вы уже владелец этой доски";
                return TrelloDAO.sendInvitation(sender.id(), id, board.getId())
                        ? null : "Приглашение недоступно для этого пользователя";
            }, failure -> {
                send.setDisable(false);
                Ui.message(status, failure == null ? "Приглашение отправлено" : failure, failure == null);
            }, error -> {
                send.setDisable(false);
                Ui.message(status, "Не удалось отправить приглашение. Проверьте подключение к базе.", false);
            });
        });

        VBox root = new VBox(14,
                new VBox(4, Ui.label("Пригласить в «" + board.getTitle() + "»", "h2"),
                        Ui.wrap("Найдём пользователя по нику, email или телефону и отправим приглашение.", "muted")),
                tabs, fields, status, buttons);
        root.getStyleClass().add("dialog-root");
        VBox.setMargin(buttons, new Insets(6, 0, 0, 0));
        dialog.setScene(Theme.scene(root, 480, 360));
        dialog.show();
    }

    private Stage modal(String title) {
        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.initOwner(MenuScene.getStage());
        stage.setTitle(title);
        return stage;
    }
}
