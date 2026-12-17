package com.example.superplanningapp.trello;

public class Card {
    private final int id;
    private final String title;
    private final String description;
    private final int listId;

    public Card(int id, String title, String description, int listId) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.listId = listId;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getListId() { return listId; }
}
