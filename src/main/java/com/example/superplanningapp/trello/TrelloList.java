package com.example.superplanningapp.trello;

public class TrelloList {
    private final int id;
    private final String title;
    private final int boardId;
    private final String color; // red, yellow, green, или null

    public TrelloList(int id, String title, int boardId, String color) {
        this.id = id;
        this.title = title;
        this.boardId = boardId;
        this.color = color;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public int getBoardId() { return boardId; }
    public String getColor() { return color; }
}
