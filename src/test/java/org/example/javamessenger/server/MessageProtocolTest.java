package org.example.javamessenger.server;

import org.example.javamessenger.model.Message;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class MessageProtocolTest {
    @Test
    void textKeepsSpacesAfterEncodingAndDecoding() {
        String text = "hello everyone, this text has spaces";
        assertEquals(text, MessageProtocol.decodeText(MessageProtocol.encodeText(text)));
    }

    @Test
    void privateMessageCanBeEncodedAndDecoded() {
        Message message = new Message(10, 1, "gio", null, 2, "private hello", LocalDateTime.now());
        Message result = MessageProtocol.decodeMessage(MessageProtocol.encodeMessage(message));
        assertEquals(10, result.getId());
        assertEquals(1, result.getSenderId());
        assertEquals(2, result.getReceiverId());
        assertEquals("private hello", result.getText());
        assertTrue(result.isPrivate());
    }

    @Test
    void groupMessageCanBeEncodedAndDecoded() {
        Message message = new Message(11, 2, "nika", 5, null, "group hello", LocalDateTime.now());
        Message result = MessageProtocol.decodeMessage(MessageProtocol.encodeMessage(message));
        assertEquals(5, result.getRoomId());
        assertEquals("group hello", result.getText());
        assertFalse(result.isPrivate());
    }

    @Test
    void invalidMessageLineThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> MessageProtocol.decodeMessage("wrong line"));
    }
}
