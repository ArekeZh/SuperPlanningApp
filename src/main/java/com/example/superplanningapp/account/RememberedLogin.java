package com.example.superplanningapp.account;

import com.example.superplanningapp.db.Sql;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.prefs.Preferences;

public final class RememberedLogin {
    private static final String KEY = "loginToken";
    private static final Preferences PREFS = Preferences.userNodeForPackage(RememberedLogin.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private RememberedLogin() {}

    public static boolean isSaved() {
        return PREFS.get(KEY, null) != null;
    }

    public static void save(User user) {
        forget();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Sql.update("""
                INSERT INTO remembered_logins (token_hash, user_id, expires_at)
                VALUES (?, ?, CURRENT_TIMESTAMP + INTERVAL '30 days')
                """, hash(token), user.id());
        PREFS.put(KEY, token);
    }

    public static User restore() {
        String token = PREFS.get(KEY, null);
        if (token == null) return null;
        User user = Sql.first("""
                SELECT u.* FROM users u JOIN remembered_logins r ON r.user_id = u.id
                WHERE r.token_hash = ? AND r.expires_at > CURRENT_TIMESTAMP
                """, UserDAO::readUser, hash(token));
        if (user == null) PREFS.remove(KEY);
        return user;
    }

    public static void forget() {
        String token = PREFS.get(KEY, null);
        if (token == null) return;
        PREFS.remove(KEY);
        Sql.update("DELETE FROM remembered_logins WHERE token_hash = ?", hash(token));
    }

    private static String hash(String token) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }
}
