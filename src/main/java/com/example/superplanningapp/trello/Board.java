package com.example.superplanningapp.trello;

import java.time.LocalDateTime;

public class Board {
    private final int id;
    private final String title;
    private final String description;
    private final int userId;
    private final LocalDateTime createdAt;

    public Board(int id, String title, String description, int userId, LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.userId = userId;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getUserId() { return userId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
