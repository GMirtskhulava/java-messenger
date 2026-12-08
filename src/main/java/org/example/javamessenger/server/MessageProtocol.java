package org.example.javamessenger.server;

import org.example.javamessenger.model.Message;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

public final class MessageProtocol {
    private MessageProtocol() {}

    public static String encodeText(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    public static String decodeText(String encoded) {
        return new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
    }

    public static String encodeMessage(Message message) {
        String destinationType = message.isPrivate() ? "P" : "G";
        int destinationId = message.isPrivate() ? message.getReceiverId() : message.getRoomId();
        return "MESSAGE " + message.getId() + " " + message.getSenderId() + " " + destinationType + " " + destinationId + " " + message.getSentAt() + " " + encodeText(message.getText());
    }

    public static Message decodeMessage(String line) {
        String[] parts = line.split(" ", 7);
        if(parts.length != 7 || !"MESSAGE".equals(parts[0])) throw new IllegalArgumentException("Invalid message line.");
        boolean group = "G".equals(parts[3]);
        int destinationId = Integer.parseInt(parts[4]);
        return new Message(Long.parseLong(parts[1]), Integer.parseInt(parts[2]), "", group ? destinationId : null, group ? null : destinationId, decodeText(parts[6]), LocalDateTime.parse(parts[5]));
    }
}
