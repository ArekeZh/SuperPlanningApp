package com.example.superplanningapp.trello;

import com.example.superplanningapp.account.User;
import com.example.superplanningapp.account.UserDAO;
import com.example.superplanningapp.db.Sql;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TrelloDAO {
    private TrelloDAO() {
    }

    public static List<Board> getAllBoards(int userId) {
        return Sql.list("""
                SELECT b.id, b.title, b.description, b.user_id, b.created_at
                FROM boards b
                WHERE b.user_id = ? OR EXISTS (
                    SELECT 1 FROM board_members m WHERE m.board_id = b.id AND m.user_id = ?
                )
                ORDER BY b.created_at DESC, b.id DESC
                """, TrelloDAO::readBoard, userId, userId);
    }

    public static Board createBoard(String title, String description, int userId) {
        return Sql.first("""
                INSERT INTO boards (title, description, user_id) VALUES (?, ?, ?) RETURNING *
                """, TrelloDAO::readBoard, title, description, userId);
    }

    public static boolean updateBoard(int boardId, String title, String description) {
        return Sql.update("UPDATE boards SET title = ?, description = ? WHERE id = ?", title, description, boardId);
    }

    public static boolean deleteBoard(int boardId) {
        return Sql.update("DELETE FROM boards WHERE id = ?", boardId);
    }

    private static Board readBoard(ResultSet row) throws SQLException {
        return new Board(row.getInt("id"), row.getString("title"), row.getString("description"),
                row.getInt("user_id"), row.getObject("created_at", LocalDateTime.class));
    }

    public static List<User> getBoardMembers(int boardId) {
        return Sql.list("""
                SELECT u.id, u.username, u.email, u.phone, u.first_name, u.last_name, u.birthday, u.avatar_path
                FROM users u JOIN board_members m ON u.id = m.user_id
                WHERE m.board_id = ? ORDER BY u.username, u.id
                """, UserDAO::readUser, boardId);
    }

    public static void removeBoardMember(int boardId, int userId) {
        Sql.update("""
                WITH removed AS (
                    DELETE FROM board_members WHERE board_id = ? AND user_id = ?
                    RETURNING board_id, user_id
                )
                INSERT INTO notifications (user_id, message, is_read)
                SELECT removed.user_id, 'Вы были исключены из доски "' || b.title || '".', FALSE
                FROM removed JOIN boards b ON b.id = removed.board_id
                """, boardId, userId);
    }

    public static void leaveBoard(int boardId, int userId, String userName) {
        Sql.update("""
                WITH removed AS (
                    DELETE FROM board_members WHERE board_id = ? AND user_id = ? RETURNING board_id
                )
                INSERT INTO notifications (user_id, message, is_read)
                SELECT b.user_id, 'Участник ' || ? || ' покинул вашу доску "' || b.title || '".', FALSE
                FROM removed JOIN boards b ON b.id = removed.board_id
                """, boardId, userId, userName);
    }

    public static boolean sendInvitation(int senderId, int receiverId, int boardId) {
        if (senderId == receiverId) {
            return false;
        }
        return Sql.update("""
                INSERT INTO invitations (sender_id, receiver_id, board_id, status)
                SELECT ?, ?, b.id, 'PENDING' FROM boards b
                WHERE b.id = ? AND b.user_id = ? AND NOT EXISTS (
                    SELECT 1 FROM board_members WHERE board_id = b.id AND user_id = ?
                )
                ON CONFLICT (receiver_id, board_id) DO UPDATE
                SET status = 'PENDING', created_at = CURRENT_TIMESTAMP, sender_id = EXCLUDED.sender_id
                """, senderId, receiverId, boardId, senderId, receiverId);
    }

    public static List<Invitation> getPendingInvitations(int userId) {
        return incomingInvitations(userId, true);
    }

    public static List<Invitation> getArchivedInvitations(int userId) {
        return incomingInvitations(userId, false);
    }

    private static List<Invitation> incomingInvitations(int userId, boolean pending) {
        return Sql.list("""
                SELECT i.id, u.username, b.title, i.status, i.created_at
                FROM invitations i JOIN users u ON i.sender_id = u.id JOIN boards b ON i.board_id = b.id
                WHERE i.receiver_id = ? AND (i.status = 'PENDING') = ?
                """, TrelloDAO::readInvitation, userId, pending);
    }

    public static List<Invitation> getOutgoingInvitations(int senderId) {
        return Sql.list("""
                SELECT i.id, u.username, b.title, i.status, i.created_at
                FROM invitations i JOIN users u ON i.receiver_id = u.id JOIN boards b ON i.board_id = b.id
                WHERE i.sender_id = ?
                """, TrelloDAO::readInvitation, senderId);
    }

    private static Invitation readInvitation(ResultSet row) throws SQLException {
        return new Invitation(row.getInt("id"), row.getString("username"), row.getString("title"),
                row.getString("status"), row.getObject("created_at", LocalDateTime.class));
    }

    public static void acceptInvitation(int invitationId, int receiverId) {
        // Membership and the invitation status change in the same transaction.
        Sql.update("""
                WITH accepted AS (
                    UPDATE invitations SET status = 'ACCEPTED'
                    WHERE id = ? AND receiver_id = ? AND status = 'PENDING'
                    RETURNING board_id, receiver_id
                )
                INSERT INTO board_members (board_id, user_id)
                SELECT board_id, receiver_id FROM accepted
                ON CONFLICT (board_id, user_id) DO NOTHING
                """, invitationId, receiverId);
    }

    public static void declineInvitation(int invitationId, int receiverId) {
        Sql.update("""
                UPDATE invitations SET status = 'DECLINED'
                WHERE id = ? AND receiver_id = ? AND status = 'PENDING'
                """, invitationId, receiverId);
    }

    public static List<Notification> getUnreadNotifications(int userId) {
        return notifications(userId, false);
    }

    public static List<Notification> getReadNotifications(int userId) {
        return notifications(userId, true);
    }

    private static List<Notification> notifications(int userId, boolean read) {
        return Sql.list("SELECT id, message, created_at FROM notifications WHERE user_id = ? AND is_read = ?",
                row -> new Notification(row.getInt("id"), row.getString("message"),
                        row.getObject("created_at", LocalDateTime.class)), userId, read);
    }

    public static void markNotificationAsRead(int notificationId, int userId) {
        Sql.update("UPDATE notifications SET is_read = TRUE WHERE id = ? AND user_id = ?", notificationId, userId);
    }

    public static List<TrelloList> getListsByBoard(int boardId) {
        return Sql.list("SELECT * FROM lists WHERE board_id = ? ORDER BY id", TrelloDAO::readList, boardId);
    }

    public static TrelloList createList(String title, int boardId) {
        return Sql.first("INSERT INTO lists (title, board_id) VALUES (?, ?) RETURNING *",
                TrelloDAO::readList, title, boardId);
    }

    public static boolean renameList(int listId, String title) {
        return Sql.update("UPDATE lists SET title = ? WHERE id = ?", title, listId);
    }

    public static boolean recolorList(int listId, String color) {
        return Sql.update("UPDATE lists SET color = ? WHERE id = ?", color, listId);
    }

    public static boolean deleteList(int listId) {
        return Sql.update("DELETE FROM lists WHERE id = ?", listId);
    }

    private static TrelloList readList(ResultSet row) throws SQLException {
        return new TrelloList(row.getInt("id"), row.getString("title"), row.getInt("board_id"), row.getString("color"));
    }

    public static List<Card> getBoardCards(int boardId, int userId) {
        return Sql.list("""
                SELECT c.* FROM cards c JOIN lists l ON c.list_id = l.id JOIN boards b ON l.board_id = b.id
                WHERE b.id = ? AND (b.user_id = ? OR EXISTS (
                    SELECT 1 FROM board_members m WHERE m.board_id = b.id AND m.user_id = ?
                ))
                ORDER BY c.card_order, c.id
                """, TrelloDAO::readCard, boardId, userId, userId);
    }

    public static List<Card> getCardsByList(int listId) {
        return Sql.list("SELECT * FROM cards WHERE list_id = ? ORDER BY card_order, id", TrelloDAO::readCard, listId);
    }

    public static Card createCard(String title, String description, int listId) {
        return createCard(title, description, listId, null);
    }

    public static Card createCard(String title, String description, int listId, LocalDate dueDate) {
        return Sql.first("INSERT INTO cards (title, description, list_id, due_date) VALUES (?, ?, ?, ?) RETURNING *",
                TrelloDAO::readCard, title, description, listId, dueDate);
    }

    public static boolean setDueDate(int cardId, LocalDate date) {
        return Sql.update("UPDATE cards SET due_date = ? WHERE id = ?", date, cardId);
    }

    public static List<DueTask> getDueTasks(int userId, LocalDate through) {
        return Sql.list("""
                SELECT c.*, b.id AS board_id, b.title AS board_title, b.description AS board_description,
                       b.user_id AS owner_id, b.created_at AS board_created_at
                FROM cards c JOIN lists l ON c.list_id = l.id JOIN boards b ON l.board_id = b.id
                WHERE c.due_date <= ? AND (b.user_id = ? OR EXISTS (
                    SELECT 1 FROM board_members m WHERE m.board_id = b.id AND m.user_id = ?
                ))
                ORDER BY c.due_date, b.id, c.id
                """, row -> new DueTask(readCard(row), new Board(row.getInt("board_id"), row.getString("board_title"),
                        row.getString("board_description"), row.getInt("owner_id"),
                        row.getObject("board_created_at", LocalDateTime.class))), through, userId, userId);
    }

    public static boolean moveCard(int cardId, int listId) {
        return Sql.update("UPDATE cards SET list_id = ? WHERE id = ?", listId, cardId);
    }

    public static boolean moveCard(int cardId, int fromList, int toList) {
        return Sql.update("""
                UPDATE cards SET list_id = target.id
                FROM lists source JOIN lists target ON target.board_id = source.board_id
                WHERE cards.id = ? AND cards.list_id = source.id AND source.id = ? AND target.id = ?
                """, cardId, fromList, toList);
    }

    public static boolean deleteCard(int cardId) {
        return Sql.update("DELETE FROM cards WHERE id = ?", cardId);
    }

    private static Card readCard(ResultSet row) throws SQLException {
        return new Card(row.getInt("id"), row.getString("title"), row.getString("description"),
                row.getInt("list_id"), row.getObject("due_date", LocalDate.class));
    }

    public record DueTask(Card card, Board board) {
    }

    public record Invitation(int id, String personName, String boardName, String status, LocalDateTime createdAt) {
    }

    public record Notification(int id, String message, LocalDateTime createdAt) {
    }
}
