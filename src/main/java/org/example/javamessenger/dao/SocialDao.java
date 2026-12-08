package org.example.javamessenger.dao;

import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.model.User;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class SocialDao {
    public static final int STATUS_NONE = 0;
    public static final int STATUS_OUTGOING_PENDING = 1;
    public static final int STATUS_INCOMING_PENDING = 2;
    public static final int STATUS_FRIENDS = 3;
    public static final int STATUS_BLOCKED_BY_ME = 4;
    public static final int STATUS_BLOCKED_BY_USER = 5;

    public List<User> searchUsers(String searchText, int currentUserId) throws SQLException {
        List<User> users = new ArrayList<>();
        String sql = "SELECT id, firstname, lastname, username, gender, birthdate, email, show_online_status, verified, avatar_color, avatar_gradient_end FROM users WHERE id<>? AND (firstname LIKE ? OR lastname LIKE ? OR username LIKE ?) ORDER BY firstname, lastname LIMIT 30";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            String search = "%" + searchText.trim() + "%";
            statement.setInt(1, currentUserId);
            statement.setString(2, search);
            statement.setString(3, search);
            statement.setString(4, search);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) users.add(mapUser(result));
            }
        }
        return users;
    }

    public List<User> getIncomingRequests(int currentUserId) throws SQLException {
        List<User> users = new ArrayList<>();
        String sql = "SELECT u.id, u.firstname, u.lastname, u.username, u.gender, u.birthdate, u.email, u.show_online_status, u.verified, u.avatar_color, u.avatar_gradient_end FROM friends f JOIN users u ON u.id=f.user_id WHERE f.friend_id=? AND f.status='pending' AND NOT EXISTS (SELECT 1 FROM blocks b WHERE (b.blocker_id=? AND b.blocked_id=u.id) OR (b.blocker_id=u.id AND b.blocked_id=?)) ORDER BY f.created_at DESC";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, currentUserId);
            statement.setInt(3, currentUserId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) users.add(mapUser(result));
            }
        }
        return users;
    }

    public List<User> getFriends(int currentUserId) throws SQLException {
        List<User> users = new ArrayList<>();
        String sql = "SELECT u.id, u.firstname, u.lastname, u.username, u.gender, u.birthdate, u.email, u.show_online_status, u.verified, u.avatar_color, u.avatar_gradient_end FROM friends f JOIN users u ON (u.id=f.friend_id AND f.user_id=?) OR (u.id=f.user_id AND f.friend_id=?) WHERE f.status='accepted' ORDER BY u.firstname, u.lastname";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, currentUserId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) users.add(mapUser(result));
            }
        }
        return users;
    }

    public List<User> getBlockedUsers(int currentUserId) throws SQLException {
        List<User> users = new ArrayList<>();
        String sql = "SELECT u.id, u.firstname, u.lastname, u.username, u.gender, u.birthdate, u.email, u.show_online_status, u.verified, u.avatar_color, u.avatar_gradient_end FROM blocks b JOIN users u ON u.id=b.blocked_id WHERE b.blocker_id=? ORDER BY u.firstname, u.lastname";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, currentUserId);
            try(ResultSet result = statement.executeQuery()) {
                while(result.next()) users.add(mapUser(result));
            }
        }
        return users;
    }

    public int countIncomingRequests(int currentUserId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM friends f WHERE f.friend_id=? AND f.status='pending' AND NOT EXISTS (SELECT 1 FROM blocks b WHERE (b.blocker_id=? AND b.blocked_id=f.user_id) OR (b.blocker_id=f.user_id AND b.blocked_id=?))";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, currentUserId);
            statement.setInt(3, currentUserId);
            try(ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    public int getStatus(int currentUserId, int otherUserId) throws SQLException {
        String blockSql = "SELECT blocker_id FROM blocks WHERE (blocker_id=? AND blocked_id=?) OR (blocker_id=? AND blocked_id=?) LIMIT 1";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(blockSql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, otherUserId);
            statement.setInt(3, otherUserId);
            statement.setInt(4, currentUserId);
            try(ResultSet result = statement.executeQuery()) {
                if(result.next()) return result.getInt("blocker_id") == currentUserId ? STATUS_BLOCKED_BY_ME : STATUS_BLOCKED_BY_USER;
            }
        }

        String friendSql = "SELECT user_id, status FROM friends WHERE (user_id=? AND friend_id=?) OR (user_id=? AND friend_id=?) LIMIT 1";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(friendSql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, otherUserId);
            statement.setInt(3, otherUserId);
            statement.setInt(4, currentUserId);
            try(ResultSet result = statement.executeQuery()) {
                if(!result.next()) return STATUS_NONE;
                if("accepted".equals(result.getString("status"))) return STATUS_FRIENDS;
                return result.getInt("user_id") == currentUserId ? STATUS_OUTGOING_PENDING : STATUS_INCOMING_PENDING;
            }
        }
    }

    public void sendRequest(int currentUserId, int otherUserId) throws SQLException {
        if(getStatus(currentUserId, otherUserId) != STATUS_NONE) return;
        String sql = "INSERT INTO friends (user_id, friend_id, status) VALUES (?, ?, 'pending')";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, otherUserId);
            statement.executeUpdate();
        }
    }

    public void acceptRequest(int currentUserId, int otherUserId) throws SQLException {
        String sql = "UPDATE friends SET status='accepted' WHERE user_id=? AND friend_id=? AND status='pending'";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, otherUserId);
            statement.setInt(2, currentUserId);
            statement.executeUpdate();
        }
    }

    public void removeFriendship(int currentUserId, int otherUserId) throws SQLException {
        String sql = "DELETE FROM friends WHERE (user_id=? AND friend_id=?) OR (user_id=? AND friend_id=?)";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, otherUserId);
            statement.setInt(3, otherUserId);
            statement.setInt(4, currentUserId);
            statement.executeUpdate();
        }
    }

    public void blockUser(int currentUserId, int otherUserId) throws SQLException {
        boolean oldAutoCommit = MySQL.connection.getAutoCommit();
        try {
            MySQL.connection.setAutoCommit(false);
            removeFriendship(currentUserId, otherUserId);
            String sql = "INSERT IGNORE INTO blocks (blocker_id, blocked_id) VALUES (?, ?)";
            try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
                statement.setInt(1, currentUserId);
                statement.setInt(2, otherUserId);
                statement.executeUpdate();
            }
            MySQL.connection.commit();
        } catch(SQLException exception) {
            MySQL.connection.rollback();
            throw exception;
        } finally {
            MySQL.connection.setAutoCommit(oldAutoCommit);
        }
    }

    public void unblockUser(int currentUserId, int otherUserId) throws SQLException {
        String sql = "DELETE FROM blocks WHERE blocker_id=? AND blocked_id=?";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, currentUserId);
            statement.setInt(2, otherUserId);
            statement.executeUpdate();
        }
    }

    private User mapUser(ResultSet result) throws SQLException {
        return new User(result.getInt("id"), result.getString("firstname"), result.getString("lastname"), result.getString("username"), result.getString("gender"), result.getObject("birthdate", LocalDate.class), result.getString("email"), result.getBoolean("show_online_status"), result.getBoolean("verified"), result.getString("avatar_color"), result.getString("avatar_gradient_end"));
    }
}
