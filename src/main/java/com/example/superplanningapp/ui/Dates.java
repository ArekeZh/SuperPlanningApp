package com.example.superplanningapp.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public final class Dates {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Ui.RU);

    private Dates() {}

    public static String deadline(LocalDate date, LocalDate today) {
        if (date.equals(today)) return "Сегодня";
        if (date.equals(today.plusDays(1))) return "Завтра";
        String formatted = date.format(FORMAT);
        return date.isBefore(today) ? "Просрочено · " + formatted : formatted;
    }
}
