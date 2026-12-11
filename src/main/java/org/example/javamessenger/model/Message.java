package org.example.javamessenger.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Message {
    public static final int SYSTEM_SENDER_ID = -1;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final long id;
    private final int senderId;
    private final String senderName;
    private final Integer roomId;
    private final Integer receiverId;
    private final String text;
    private final LocalDateTime sentAt;

    public Message(long id, int senderId, String senderName, Integer roomId, Integer receiverId, String text, LocalDateTime sentAt) {
        this.id = id;
        this.senderId = senderId;
        this.senderName = senderName;
        this.roomId = roomId;
        this.receiverId = receiverId;
        this.text = text;
        this.sentAt = sentAt;
    }

    public long getId() { return id; }
    public int getSenderId() { return senderId; }
    public String getSenderName() { return senderName; }
    public Integer getRoomId() { return roomId; }
    public Integer getReceiverId() { return receiverId; }
    public String getText() { return text; }
    public LocalDateTime getSentAt() { return sentAt; }
    public boolean isPrivate() { return receiverId != null; }
    public boolean isSystemNotification() { return senderId == SYSTEM_SENDER_ID; }
    public String format() { return "[" + sentAt.format(TIME_FORMAT) + "] " + senderName + ": " + text; }
}
