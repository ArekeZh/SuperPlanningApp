package com.example.superplanningapp.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class Sql {
    private Sql() {
    }

    @FunctionalInterface
    public interface Row<T> {
        T read(ResultSet result) throws SQLException;
    }

    public static final class Failure extends RuntimeException {
        public Failure(SQLException cause) {
            super("Ошибка PostgreSQL (SQLSTATE " + cause.getSQLState() + ")", cause);
        }

        public boolean isUniqueViolation() {
            return "23505".equals(((SQLException) getCause()).getSQLState());
        }
    }

    public static <T> List<T> list(String sql, Row<T> row, Object... args) {
        return query(sql, result -> {
            List<T> rows = new ArrayList<>();
            while (result.next()) {
                rows.add(row.read(result));
            }
            return rows;
        }, args);
    }

    public static <T> T first(String sql, Row<T> row, Object... args) {
        return query(sql, result -> result.next() ? row.read(result) : null, args);
    }

    private static <T> T query(String sql, Row<T> read, Object[] args) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            try (ResultSet result = statement.executeQuery()) {
                return read.read(result);
            }
        } catch (SQLException error) {
            throw new Failure(error);
        }
    }

    public static boolean update(String sql, Object... args) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            return statement.executeUpdate() > 0;
        } catch (SQLException error) {
            throw new Failure(error);
        }
    }

    private static void bind(PreparedStatement statement, Object[] args) throws SQLException {
        for (int index = 0; index < args.length; index++) {
            statement.setObject(index + 1, args[index]);
        }
    }
}
