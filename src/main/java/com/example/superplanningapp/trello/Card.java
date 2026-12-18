package com.example.superplanningapp.trello;

import java.time.LocalDate;

public class Card {
    private final int id;
    private final String title;
    private final String description;
    private final int listId;

    private final LocalDate dueDate;

    public Card(int id, String title, String description, int listId, LocalDate dueDate) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.listId = listId;
        this.dueDate = dueDate;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getListId() { return listId; }
    public LocalDate getDueDate() { return dueDate; }
}
