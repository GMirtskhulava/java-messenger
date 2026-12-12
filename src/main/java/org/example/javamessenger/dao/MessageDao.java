package org.example.javamessenger.dao;

import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.model.Message;
import org.example.javamessenger.model.User;
import org.example.javamessenger.model.GroupChat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

public class MessageDao implements AutoCloseable {
    private final Connection connection;
    private final boolean ownsConnection;

    public MessageDao() {
        this(MySQL.connection, false);
    }

    private MessageDao(Connection connection, boolean ownsConnection) {
        this.connection = connection;
        this.ownsConnection = ownsConnection;
    }

    public static MessageDao open() throws SQLException {
        return new MessageDao(MySQL.openConnection(), true);
    }

    public synchronized boolean userExists(int userId) throws SQLException {
        try(PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM users WHERE id=?")) {
            statement.setInt(1, userId);
            try(ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public synchronized OptionalInt findUserIdByAuthToken(String token) throws SQLException {
        String sql = "SELECT user_id FROM auth_tokens WHERE token=? AND expires_at>CURRENT_TIMESTAMP LIMIT 1";
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, token);
            try(ResultSet result = statement.executeQuery()) {
                return result.next() ? OptionalInt.of(result.getInt("user_id")) : OptionalInt.empty();
            }
        }
    }

    public synchronized Optional<IssuedToken> authenticateAndCreateToken(String email, String password) throws SQLException {
        String loginSql = "SELECT id FROM users WHERE email=? AND password=SHA2(?, 256) LIMIT 1";
        int userId;
        try(PreparedStatement statement = connection.prepareStatement(loginSql)) {
            statement.setString(1, email);
            statement.setString(2, password);
            try(ResultSet result = statement.executeQuery()) {
                if(!result.next()) return Optional.empty();
                userId = result.getInt("id");
            }
        }

        String token = UUID.randomUUID().toString();
        LocalDateTime expiresAt = LocalDateTime.now().plusDays(7);
        try(PreparedStatement statement = connection.prepareStatement("INSERT INTO auth_tokens (user_id, token, expires_at) VALUES (?, ?, ?)")) {
            statement.setInt(1, userId);
            statement.setString(2, token);
            statement.setObject(3, expiresAt);
            statement.executeUpdate();
        }
        return Optional.of(new IssuedToken(userId, token, expiresAt));
    }

    public record IssuedToken(int userId, String token, LocalDateTime expiresAt) {}

    public synchronized boolean canMessage(int firstUserId, int secondUserId) throws SQLException {
        String sql = "SELECT 1 FROM blocks WHERE (blocker_id=? AND blocked_id=?) OR (blocker_id=? AND blocked_id=?) LIMIT 1";
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, firstUserId);
            statement.setInt(2, secondUserId);
            statement.setInt(3, secondUserId);
            statement.setInt(4, firstUserId);
            try(ResultSet result = statement.executeQuery()) {
                return !result.next();
            }
        }
    }

    public synchronized Message savePrivateMessage(int senderId, int receiverId, String text) throws SQLException {
        String insert = "INSERT INTO messages (sender_id, receiver_id, text) VALUES (?, ?, ?)";
        try(PreparedStatement statement = connection.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, senderId);
            statement.setInt(2, receiverId);
            statement.setString(3, text);
            statement.executeUpdate();
            try(ResultSet keys = statement.getGeneratedKeys()) {
                if(!keys.next()) throw new SQLException("Could not read the new message id.");
                return findById(keys.getLong(1));
            }
        }
    }

    public synchronized GroupChat createGroup(int ownerId, String displayName, List<Integer> memberIds) throws SQLException {
        String roomName = "group-" + UUID.randomUUID().toString().substring(0, 20);
        connection.setAutoCommit(false);
        try {
            int roomId;
            try(PreparedStatement room = connection.prepareStatement("INSERT INTO rooms (name, display_name, owner_id, is_group) VALUES (?, ?, ?, TRUE)", Statement.RETURN_GENERATED_KEYS)) {
                room.setString(1, roomName);
                room.setString(2, displayName);
                room.setInt(3, ownerId);
                room.executeUpdate();
                try(ResultSet keys = room.getGeneratedKeys()) {
                    if(!keys.next()) throw new SQLException("Could not create group chat.");
                    roomId = keys.getInt(1);
                }
            }
            try(PreparedStatement member = connection.prepareStatement("INSERT IGNORE INTO group_members (room_id, user_id) VALUES (?, ?)")) {
                member.setInt(1, roomId);
                member.setInt(2, ownerId);
                member.addBatch();
                for(int memberId : memberIds) {
                    member.setInt(1, roomId);
                    member.setInt(2, memberId);
                    member.addBatch();
                }
                member.executeBatch();
            }
            connection.commit();
            return new GroupChat(roomId, displayName);
        } catch(SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    public synchronized List<GroupChat> findGroupsForUser(int userId) throws SQLException {
        List<GroupChat> groups = new ArrayList<>();
        String sql = "SELECT r.id, r.display_name FROM group_members gm JOIN rooms r ON r.id=gm.room_id WHERE gm.user_id=? AND r.is_group=TRUE ORDER BY COALESCE((SELECT MAX(id) FROM messages WHERE room_id=r.id), 0) DESC, r.created_at DESC";
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) groups.add(new GroupChat(result.getInt("id"), result.getString("display_name")));
            }
        }
        return groups;
    }

    public synchronized List<Integer> findGroupMemberIds(int roomId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try(PreparedStatement statement = connection.prepareStatement("SELECT user_id FROM group_members WHERE room_id=?")) {
            statement.setInt(1, roomId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) ids.add(result.getInt(1));
            }
        }
        return ids;
    }

    public synchronized boolean isGroupMember(int roomId, int userId) throws SQLException {
        try(PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM group_members WHERE room_id=? AND user_id=?")) {
            statement.setInt(1, roomId);
            statement.setInt(2, userId);
            try(ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public synchronized List<Integer> findVisibleGroupMemberIds(int roomId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        String sql = "SELECT gm.user_id FROM group_members gm JOIN users u ON u.id=gm.user_id WHERE gm.room_id=? AND u.show_online_status=1";
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, roomId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) ids.add(result.getInt(1));
            }
        }
        return ids;
    }

    public synchronized void leaveGroup(int roomId, int userId) throws SQLException {
        try(PreparedStatement statement = connection.prepareStatement("DELETE FROM group_members WHERE room_id=? AND user_id=?")) {
            statement.setInt(1, roomId);
            statement.setInt(2, userId);
            statement.executeUpdate();
        }
    }

    public synchronized List<Integer> addGroupMembers(int roomId, List<Integer> userIds) throws SQLException {
        List<Integer> addedIds = new ArrayList<>();
        try(PreparedStatement statement = connection.prepareStatement("INSERT IGNORE INTO group_members (room_id, user_id) VALUES (?, ?)")) {
            for(int userId : userIds) {
                statement.setInt(1, roomId);
                statement.setInt(2, userId);
                if(statement.executeUpdate() == 1) addedIds.add(userId);
            }
        }
        return addedIds;
    }

    public synchronized String findGroupName(int roomId) throws SQLException {
        try(PreparedStatement statement = connection.prepareStatement("SELECT display_name FROM rooms WHERE id=? AND is_group=TRUE")) {
            statement.setInt(1, roomId);
            try(ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }

    public synchronized String findUserDisplayName(int userId) throws SQLException {
        try(PreparedStatement statement = connection.prepareStatement("SELECT CONCAT(firstname, ' ', lastname) FROM users WHERE id=?")) {
            statement.setInt(1, userId);
            try(ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : "A user";
            }
        }
    }

    public synchronized Message saveGroupMessage(int senderId, int roomId, String text) throws SQLException {
        try(PreparedStatement statement = connection.prepareStatement("INSERT INTO messages (sender_id, room_id, text) VALUES (?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, senderId);
            statement.setInt(2, roomId);
            statement.setString(3, text);
            statement.executeUpdate();
            try(ResultSet keys = statement.getGeneratedKeys()) {
                if(!keys.next()) throw new SQLException("Could not read the new message id.");
                return findById(keys.getLong(1));
            }
        }
    }

    public synchronized List<Message> findGroupHistory(int roomId, int limit) throws SQLException {
        List<Message> resultMessages = new ArrayList<>();
        String sql = "SELECT * FROM (SELECT m.id, m.sender_id, u.username sender_name, m.room_id, m.receiver_id, m.text, m.sent_at FROM messages m JOIN users u ON u.id=m.sender_id WHERE m.room_id=? ORDER BY m.id DESC LIMIT ?) recent ORDER BY id";
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, roomId);
            statement.setInt(2, Math.max(1, limit));
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) resultMessages.add(mapMessage(result));
            }
        }
        return resultMessages;
    }

    public synchronized void saveReaction(long messageId, int userId, String reaction) throws SQLException {
        String sql = "INSERT INTO message_reactions (message_id, user_id, reaction) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE reaction=VALUES(reaction), created_at=CURRENT_TIMESTAMP";
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, messageId);
            statement.setInt(2, userId);
            statement.setString(3, reaction);
            statement.executeUpdate();
        }
    }

    public synchronized List<String> findReactions(long messageId) throws SQLException {
        List<String> reactions = new ArrayList<>();
        try(PreparedStatement statement = connection.prepareStatement("SELECT user_id, reaction FROM message_reactions WHERE message_id=? ORDER BY created_at")) {
            statement.setLong(1, messageId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) reactions.add(result.getInt("user_id") + ":" + result.getString("reaction"));
            }
        }
        return reactions;
    }

    public synchronized List<Integer> findMessageParticipantIds(long messageId) throws SQLException {
        Integer roomId;
        List<Integer> userIds;
        try(PreparedStatement statement = connection.prepareStatement("SELECT sender_id, receiver_id, room_id FROM messages WHERE id=?")) {
            statement.setLong(1, messageId);
            try(ResultSet result = statement.executeQuery()) {
                if(!result.next()) return List.of();
                roomId = (Integer) result.getObject("room_id");
                userIds = roomId == null ? List.of(result.getInt("sender_id"), result.getInt("receiver_id")) : null;
            }
        }
        return roomId == null ? userIds : findGroupMemberIds(roomId);
    }

    public synchronized List<Message> findPrivateHistory(int firstUserId, int secondUserId, int limit) throws SQLException {
        String sql = "SELECT * FROM (SELECT m.id, m.sender_id, u.username sender_name, m.room_id, m.receiver_id, m.text, m.sent_at FROM messages m JOIN users u ON u.id=m.sender_id WHERE m.room_id IS NULL AND ((m.sender_id=? AND m.receiver_id=?) OR (m.sender_id=? AND m.receiver_id=?)) ORDER BY m.id DESC LIMIT ?) recent ORDER BY id";
        List<Message> messages = new ArrayList<>();
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, firstUserId);
            statement.setInt(2, secondUserId);
            statement.setInt(3, secondUserId);
            statement.setInt(4, firstUserId);
            statement.setInt(5, Math.max(1, limit));
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) messages.add(mapMessage(result));
            }
        }
        return messages;
    }

    public synchronized List<User> findConversationUsers(int userId) throws SQLException {
        String sql = "SELECT u.id, u.firstname, u.lastname, u.username, u.gender, u.birthdate, u.email, u.show_online_status, u.verified, u.avatar_color, u.avatar_gradient_end, MAX(m.id) last_message FROM messages m JOIN users u ON u.id=CASE WHEN m.sender_id=? THEN m.receiver_id ELSE m.sender_id END WHERE m.room_id IS NULL AND (m.sender_id=? OR m.receiver_id=?) GROUP BY u.id, u.firstname, u.lastname, u.username, u.gender, u.birthdate, u.email, u.show_online_status, u.verified, u.avatar_color, u.avatar_gradient_end ORDER BY last_message DESC";
        List<User> users = new ArrayList<>();
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);
            statement.setInt(3, userId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) users.add(new User(result.getInt("id"), result.getString("firstname"), result.getString("lastname"), result.getString("username"), result.getString("gender"), result.getObject("birthdate", LocalDate.class), result.getString("email"), result.getBoolean("show_online_status"), result.getBoolean("verified"), result.getString("avatar_color"), result.getString("avatar_gradient_end")));
            }
        }
        return users;
    }

    private Message findById(long id) throws SQLException {
        String sql = "SELECT m.id, m.sender_id, u.username sender_name, m.room_id, m.receiver_id, m.text, m.sent_at FROM messages m JOIN users u ON u.id=m.sender_id WHERE m.id=?";
        try(PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try(ResultSet result = statement.executeQuery()) {
                if(!result.next()) throw new SQLException("The saved message was not found.");
                return mapMessage(result);
            }
        }
    }

    private Message mapMessage(ResultSet result) throws SQLException {
        Object room = result.getObject("room_id");
        Object receiver = result.getObject("receiver_id");
        return new Message(result.getLong("id"), result.getInt("sender_id"), result.getString("sender_name"), room == null ? null : ((Number) room).intValue(), receiver == null ? null : ((Number) receiver).intValue(), result.getString("text"), result.getObject("sent_at", LocalDateTime.class));
    }

    @Override
    public void close() throws SQLException {
        if(ownsConnection && !connection.isClosed()) connection.close();
    }
}
