package org.example.javamessenger.model;

public class GroupChat {
    private final int id;
    private final String name;

    public GroupChat(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() { return id; }
    public String getName() { return name; }
}
