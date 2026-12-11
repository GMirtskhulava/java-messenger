package org.example.javamessenger.server;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChatServiceTest {
    @Test
    void addOnlineTwiceWithSameUserIdReturnsFalse() {
        ChatService chat = new ChatService();
        assertTrue(chat.addOnline(new FakeRecipient(1)));
        assertFalse(chat.addOnline(new FakeRecipient(1)));
    }

    @Test
    void sendPrivateToOfflineUserReturnsFalse() {
        assertFalse(new ChatService().sendPrivate(99, "hello"));
    }

    @Test
    void sendToUsersOnlyReachesSelectedUsers() {
        ChatService chat = new ChatService();
        FakeRecipient first = new FakeRecipient(1);
        FakeRecipient second = new FakeRecipient(2);
        FakeRecipient third = new FakeRecipient(3);
        chat.addOnline(first);
        chat.addOnline(second);
        chat.addOnline(third);
        chat.sendToUsers(List.of(1, 3), "hello");
        assertEquals(List.of("hello"), first.lines);
        assertTrue(second.lines.isEmpty());
        assertEquals(List.of("hello"), third.lines);
    }

    @Test
    void countOnlineOnlyCountsGivenOnlineUsers() {
        ChatService chat = new ChatService();
        chat.addOnline(new FakeRecipient(1));
        chat.addOnline(new FakeRecipient(3));
        assertEquals(2, chat.countOnline(List.of(1, 2, 3, 4)));
    }

    private static class FakeRecipient implements Recipient {
        private final int id;
        private final List<String> lines = new ArrayList<>();

        FakeRecipient(int id) { this.id = id; }
        @Override public int getUserId() { return id; }
        @Override public void send(String line) { lines.add(line); }
    }
}
