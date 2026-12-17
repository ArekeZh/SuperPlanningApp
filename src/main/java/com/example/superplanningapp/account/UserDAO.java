package com.example.superplanningapp.account;

import com.example.superplanningapp.db.Sql;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.ResultSet;
import java.sql.SQLException;

public final class UserDAO {
    private static final String PROFILE_COLUMNS =
            "id, username, email, phone, first_name, last_name, birthday, avatar_path";

    private UserDAO() {
    }

    public static User registerUser(String username, String email, String phone, String password) {
        return Sql.first("""
                INSERT INTO users (username, email, phone, password_hash)
                VALUES (?, ?, ?, ?)
                RETURNING
                """ + PROFILE_COLUMNS, UserDAO::readUser, username, email, phone,
                BCrypt.hashpw(password, BCrypt.gensalt()));
    }

    public static User loginUser(String login, String password) {
        return Sql.first("SELECT " + PROFILE_COLUMNS + ", password_hash FROM users "
                        + "WHERE email = ? OR phone = ? OR username = ?",
                row -> BCrypt.checkpw(password, row.getString("password_hash")) ? readUser(row) : null,
                login, login, login);
    }

    public static void updateName(int id, String firstName, String lastName) {
        Sql.update("UPDATE users SET first_name = ?, last_name = ? WHERE id = ?", firstName, lastName, id);
    }

    public static void updateBirthday(int id, String date) {
        Sql.update("UPDATE users SET birthday = ? WHERE id = ?", date, id);
    }

    public static void updatePhoto(int id, String avatarPath) {
        Sql.update("UPDATE users SET avatar_path = ? WHERE id = ?", avatarPath, id);
    }

    public static User getUserById(int id) {
        return Sql.first("SELECT " + PROFILE_COLUMNS + " FROM users WHERE id = ?", UserDAO::readUser, id);
    }

    public static int findUserIdByUsername(String username) {
        return findUserId("SELECT id FROM users WHERE username = ?", username);
    }

    public static int findUserIdByEmail(String email) {
        return findUserId("SELECT id FROM users WHERE email = ?", email);
    }

    public static int findUserIdByPhone(String phone) {
        return findUserId("SELECT id FROM users WHERE phone = ?", phone);
    }

    private static int findUserId(String sql, String value) {
        Integer id = Sql.first(sql, row -> row.getInt(1), value);
        return id == null ? -1 : id;
    }

    public static User readUser(ResultSet row) throws SQLException {
        return new User(row.getInt("id"), row.getString("username"), row.getString("email"),
                row.getString("phone"), row.getString("first_name"), row.getString("last_name"),
                row.getString("birthday"), row.getString("avatar_path"));
    }
}
