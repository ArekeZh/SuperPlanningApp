package com.example.superplanningapp.trello;

import java.time.LocalDate;

public record Card(int id, String title, String description, int listId, LocalDate dueDate) {
    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getListId() { return listId; }
    public LocalDate getDueDate() { return dueDate; }
}
