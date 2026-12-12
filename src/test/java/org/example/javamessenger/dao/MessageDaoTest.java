package org.example.javamessenger.dao;

import org.example.javamessenger.TestDatabase;
import org.example.javamessenger.model.GroupChat;
import org.example.javamessenger.model.Message;
import org.example.javamessenger.model.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MessageDaoTest {
    private Connection connection;
    private MessageDao messages;
    private User gio;
    private User nika;

    @BeforeEach
    void setUp() throws Exception {
        connection = TestDatabase.connect();
        TestDatabase.clear(connection);
        UserDao users = new UserDao();
        messages = new MessageDao();
        gio = users.register("Giorgi", "Test", "gio", "Male", LocalDate.of(2000, 1, 1), "gio@test.ge", "Password1");
        nika = users.register("Nika", "Test", "nika", "Male", LocalDate.of(2000, 1, 1), "nika@test.ge", "Password1@.123!");
    }

    @AfterEach
    void close() throws Exception {
        if(messages != null) messages.close();
        if(connection != null) connection.close();
    }

    @Test
    void savedPrivateMessageHasIdSenderNameAndTime() throws Exception {
        Message message = messages.savePrivateMessage(gio.getId(), nika.getId(), "hello nika");
        assertTrue(message.getId() > 0);
        assertEquals("gio", message.getSenderName());
        assertNotNull(message.getSentAt());
        assertEquals("hello nika", message.getText());
    }

    @Test
    void authenticationTokenIdentifiesItsOwnerAndRejectsExpiredTokens() throws Exception {
        insertToken(gio.getId(), "valid-token", LocalDateTime.now().plusHours(1));
        insertToken(nika.getId(), "expired-token", LocalDateTime.now().minusHours(1));

        assertEquals(gio.getId(), messages.findUserIdByAuthToken("valid-token").orElseThrow());
        assertTrue(messages.findUserIdByAuthToken("expired-token").isEmpty());
        assertTrue(messages.findUserIdByAuthToken("unknown-token").isEmpty());
    }

    @Test
    void serverChecksPasswordBeforeIssuingAuthenticationToken() throws Exception {
        assertTrue(messages.authenticateAndCreateToken("gio@test.ge", "wrong-password").isEmpty());

        var issuedToken = messages.authenticateAndCreateToken("gio@test.ge", "Password1").orElseThrow();

        assertEquals(gio.getId(), issuedToken.userId());
        assertEquals(gio.getId(), messages.findUserIdByAuthToken(issuedToken.token()).orElseThrow());
        assertTrue(issuedToken.expiresAt().isAfter(LocalDateTime.now()));
    }

    private void insertToken(int userId, String token, LocalDateTime expiresAt) throws Exception {
        try(PreparedStatement statement = connection.prepareStatement("INSERT INTO auth_tokens (user_id, token, expires_at) VALUES (?, ?, ?)")) {
            statement.setInt(1, userId);
            statement.setString(2, token);
            statement.setTimestamp(3, Timestamp.valueOf(expiresAt));
            statement.executeUpdate();
        }
    }

    @Test
    void groupHistoryReturnsNewestTwentyOldestFirst() throws Exception {
        GroupChat group = messages.createGroup(gio.getId(), "Java", List.of(nika.getId()));
        GroupChat other = messages.createGroup(gio.getId(), "Other", List.of(nika.getId()));
        for(int i = 1; i <= 25; i++) messages.saveGroupMessage(gio.getId(), group.getId(), "message " + i);
        messages.saveGroupMessage(gio.getId(), other.getId(), "not included");

        List<Message> history = messages.findGroupHistory(group.getId(), 20);

        assertEquals(20, history.size());
        assertEquals("message 6", history.getFirst().getText());
        assertEquals("message 25", history.getLast().getText());
        assertTrue(history.stream().allMatch(message -> message.getRoomId() == group.getId()));
    }

    @Test
    void groupContainsOwnerAndSelectedMembers() throws Exception {
        GroupChat group = messages.createGroup(gio.getId(), "Java", List.of(nika.getId()));
        assertEquals(List.of(gio.getId(), nika.getId()), messages.findGroupMemberIds(group.getId()).stream().sorted().toList());
        assertTrue(messages.isGroupMember(group.getId(), gio.getId()));
        assertTrue(messages.isGroupMember(group.getId(), nika.getId()));
    }
}
