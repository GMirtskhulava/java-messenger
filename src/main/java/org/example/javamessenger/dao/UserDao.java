package org.example.javamessenger.dao;

import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.model.User;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

public class UserDao {
    public Optional<User> login(String email, String password) throws SQLException {
//        System.out.println(email + " " + password);

        String sql = "SELECT id, firstname, lastname, username, gender, birthdate, email, show_online_status, verified, avatar_color, avatar_gradient_end FROM users WHERE email=? AND password=SHA2(?, 256)";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql);
        statement.setString(1, email.trim());
        statement.setString(2, password);

        ResultSet result = statement.executeQuery();
        if(!result.next()) return Optional.empty();
        return Optional.of(mapUser(result));
    }



    public User register(String firstName, String lastName, String username, String gender, LocalDate birthDate, String email, String password) throws SQLException {
        String sql = "INSERT INTO users (firstname, lastname, username, gender, birthdate, email, password, created_at) VALUES (?, ?, ?, ?, ?, ?, SHA2(?, 256), ?)";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        statement.setString(1, firstName.trim());
        statement.setString(2, lastName.trim());
        statement.setString(3, username.trim().toLowerCase());
        statement.setString(4, gender);
        statement.setObject(5, birthDate);
        statement.setString(6, email.trim().toLowerCase());
        statement.setString(7, password);
        statement.setObject(8, LocalDateTime.now());
        statement.executeUpdate();

        ResultSet keys = statement.getGeneratedKeys();
        if(!keys.next()) throw new SQLException("Error: can't get new user id");
        return new User(keys.getInt(1), firstName.trim(), lastName.trim(), username.trim().toLowerCase(), gender, birthDate, email.trim().toLowerCase());
    }

    public Optional<User> findById(int id) throws SQLException {
        String sql = "SELECT id, firstname, lastname, username, gender, birthdate, email, show_online_status, verified, avatar_color, avatar_gradient_end FROM users WHERE id=?";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql);
        statement.setInt(1, id);
        ResultSet result = statement.executeQuery();
        return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
    }

    public boolean emailExists(String email) throws SQLException {
        return valueExists("email", email);
    }
    public boolean usernameExists(String username) throws SQLException {
        return valueExists("username", username);
    }

    public void updateProfile(User user, String firstName, String lastName, String username, String email, boolean showOnlineStatus) throws SQLException {
        if(valueExistsForOtherUser("email", email, user.getId())) throw new SQLException("That email is already used by another account.");
        if(valueExistsForOtherUser("username", username, user.getId())) throw new SQLException("That username is already taken.");
        String sql = "UPDATE users SET firstname=?, lastname=?, username=?, email=?, show_online_status=? WHERE id=?";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setString(1, firstName.trim());
            statement.setString(2, lastName.trim());
            statement.setString(3, username.trim().toLowerCase());
            statement.setString(4, email.trim().toLowerCase());
            statement.setBoolean(5, showOnlineStatus);
            statement.setInt(6, user.getId());
            statement.executeUpdate();
        }
        user.setFirstName(firstName.trim());
        user.setLastName(lastName.trim());
        user.setUsername(username.trim().toLowerCase());
        user.setEmail(email.trim().toLowerCase());
        user.setShowOnlineStatus(showOnlineStatus);
    }

    public void updateAvatar(User user, String color, String gradientEnd) throws SQLException {
        String sql = "UPDATE users SET avatar_color=?, avatar_gradient_end=? WHERE id=?";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setString(1, color);
            statement.setString(2, user.isVerified() ? gradientEnd : null);
            statement.setInt(3, user.getId());
            statement.executeUpdate();
        }
        user.setAvatarColor(color);
        user.setAvatarGradientEnd(user.isVerified() ? gradientEnd : null);
    }

    public void changePassword(int userId, String password) throws SQLException {
        String sql = "UPDATE users SET password=SHA2(?, 256) WHERE id=?";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setString(1, password);
            statement.setInt(2, userId);
            statement.executeUpdate();
        }
    }

    public void setVerified(User user) throws SQLException {
        String sql = "UPDATE users SET verified=TRUE WHERE id=?";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setInt(1, user.getId());
            statement.executeUpdate();
        }
        user.setVerified(true);
    }


    public String generateUsername(String firstName, String lastName) throws SQLException {
        String first = normalizeUsernamePart(firstName);
        String last = normalizeUsernamePart(lastName);
        String base = (first + (first.isEmpty() || last.isEmpty() ? "" : ".") + last);
        if(base.isEmpty()) base = "user";
        if(base.length() > 44) base = base.substring(0, 44);
        String candidate = base;
        int suffix = 1;
        while(usernameExists(candidate)) candidate = base + suffix++;
        return candidate;
    }

    private boolean valueExists(String column, String value) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE " + column + " = ? LIMIT 1";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql);
        statement.setString(1, value.trim());
        ResultSet result = statement.executeQuery();
        return result.next();
    }

    private boolean valueExistsForOtherUser(String column, String value, int userId) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE " + column + "=? AND id<>? LIMIT 1";
        try(PreparedStatement statement = MySQL.connection.prepareStatement(sql)) {
            statement.setString(1, value.trim());
            statement.setInt(2, userId);
            try(ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private String normalizeUsernamePart(String value) {
        if(value == null) return "";
        String lowerValue = value.toLowerCase();
        StringBuilder normalizedValue = new StringBuilder();
        for(int i = 0; i < lowerValue.length(); i++) {
            char character = lowerValue.charAt(i);
            if(character >= 'a' && character <= 'z' || character >= '0' && character <= '9') normalizedValue.append(character);
        }
        return normalizedValue.toString();
    }


    private User mapUser(ResultSet result) throws SQLException {
        return new User(result.getInt("id"), result.getString("firstname"), result.getString("lastname"), result.getString("username"), result.getString("gender"), result.getObject("birthdate", LocalDate.class), result.getString("email"), result.getBoolean("show_online_status"), result.getBoolean("verified"), result.getString("avatar_color"), result.getString("avatar_gradient_end"));
    }
}
