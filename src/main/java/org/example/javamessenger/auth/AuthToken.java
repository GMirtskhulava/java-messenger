package org.example.javamessenger.auth;

import org.example.javamessenger.dao.UserDao;
import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.model.User;
import org.example.javamessenger.utils.Serialization;

import java.io.IOException;
import java.io.Serial;
import java.io.Serializable;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class AuthToken implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final String SESSION_FILE = "session.ser";
    private static final int SESSION_HOURS = 24 * 7; //

    private String token;
    private LocalDateTime expiresAt;

    private AuthToken(String token, LocalDateTime expiresAt) {
        setToken(token);
        setExpiresAt(expiresAt);
    }

    public static AuthToken create(int userId) throws SQLException, IOException {
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(SESSION_HOURS);
        AuthToken authToken = new AuthToken(UUID.randomUUID().toString(), expiresAt);
        String sql = "INSERT INTO auth_tokens (user_id, token, expires_at) VALUES (?, ?, ?)";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql);
        statement.setInt(1, userId);
        statement.setString(2, authToken.token);
        statement.setObject(3, expiresAt);
        statement.executeUpdate();

        Serialization.serializeObject(authToken, SESSION_FILE);
        return authToken;
    }

    public static Optional<User> restoreSession() {
        if(!Serialization.fileExists(SESSION_FILE)) return Optional.empty();
        try {
            Object saved = Serialization.deserializeObject(SESSION_FILE);
            if(!(saved instanceof AuthToken authToken)) return Optional.empty();
            return authToken.validate();
        } catch (IOException | ClassNotFoundException | SQLException exception) {
            System.out.println("[AuthToken] Could not restore session: " + exception.getMessage());
            return Optional.empty();
        }
    }

    public Optional<User> validate() throws SQLException, IOException {
        String sql = "SELECT user_id, expires_at FROM auth_tokens WHERE token=? LIMIT 1";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql);
        statement.setString(1, token);
        ResultSet result = statement.executeQuery();
        if(!result.next()) {
            clearSavedSession();
            return Optional.empty();
        }
        LocalDateTime databaseExpiry = result.getObject("expires_at", LocalDateTime.class);
        if(databaseExpiry.isBefore(LocalDateTime.now())) {
            deleteFromDatabase();
            clearSavedSession();
            return Optional.empty();
        }
        Optional<User> user = new UserDao().findById(result.getInt("user_id"));
        if(user.isEmpty()) clearSavedSession();
        return user;
    }

    public static void logout() {
        if(Serialization.fileExists(SESSION_FILE)) {
            try {
                Object saved = Serialization.deserializeObject(SESSION_FILE);
                if(saved instanceof AuthToken authToken) authToken.deleteFromDatabase();
            } catch (IOException | ClassNotFoundException | SQLException exception) {
                System.out.println("[AuthToken] Could not remove token: " + exception.getMessage());
            }
        }
        clearSavedSession();
        AuthSession.clear();
    }

    private void deleteFromDatabase() throws SQLException {
        PreparedStatement statement = MySQL.connection.prepareStatement("DELETE FROM auth_tokens WHERE token=?");
        statement.setString(1, token);
        statement.executeUpdate();
    }

    private static void clearSavedSession() {
        try {
            Serialization.serializeObject(null, SESSION_FILE);
        } catch (IOException exception) {
            System.out.println("[AuthToken] Could not clear local session: " + exception.getMessage());
        }
    }


    public String getToken() {
        return token;
    }
    public void setToken(String token) {
        this.token = token;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }
}
