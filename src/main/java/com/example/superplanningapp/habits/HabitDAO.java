package com.example.superplanningapp.habits;

import com.example.superplanningapp.db.Sql;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HabitDAO {
    private HabitDAO() {
    }

    public static List<Habit> getHabitsForUser(int userId, LocalDate date) {
        return Sql.list("""
                SELECT h.id, h.title, hc.id IS NOT NULL AS completed
                FROM habits h
                LEFT JOIN habit_completions hc ON h.id = hc.habit_id AND hc.completion_date = ?
                WHERE h.user_id = ?
                ORDER BY h.id
                """, row -> new Habit(row.getInt("id"), row.getString("title"), row.getBoolean("completed")), date, userId);
    }

    public static Map<Integer, Integer> getMonthlyCompletionCounts(int userId, YearMonth month) {
        Map<Integer, Integer> counts = new HashMap<>();
        var days = Sql.list("""
                SELECT EXTRACT(DAY FROM completion_date) AS day, COUNT(*) AS completions
                FROM habit_completions hc
                JOIN habits h ON hc.habit_id = h.id
                WHERE h.user_id = ? AND completion_date >= ? AND completion_date < ?
                GROUP BY day
                """, row -> Map.entry(row.getInt("day"), row.getInt("completions")),
                userId, month.atDay(1), month.plusMonths(1).atDay(1));
        days.forEach(day -> counts.put(day.getKey(), day.getValue()));
        return counts;
    }

    public static void createHabit(int userId, String title) {
        Sql.update("INSERT INTO habits (user_id, title, color) VALUES (?, ?, 'blue')", userId, title);
    }

    public static void deleteHabit(int habitId) {
        Sql.update("DELETE FROM habits WHERE id = ?", habitId);
    }

    public static void toggleHabitCompletion(int habitId, LocalDate date, boolean completed) {
        if (completed) {
            Sql.update("""
                    INSERT INTO habit_completions (habit_id, completion_date) VALUES (?, ?)
                    ON CONFLICT (habit_id, completion_date) DO NOTHING
                    """, habitId, date);
        } else {
            Sql.update("DELETE FROM habit_completions WHERE habit_id = ? AND completion_date = ?", habitId, date);
        }
    }
}
