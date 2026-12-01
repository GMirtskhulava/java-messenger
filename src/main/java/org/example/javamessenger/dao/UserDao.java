package org.example.javamessenger.dao;

import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.model.User;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;

public class UserDao {
    public Optional<User> login(String email, String password) throws SQLException {
//        System.out.println(email + " " + password);

        String sql = "SELECT id, firstname, lastname, username, gender, birthdate, email, password FROM users WHERE email=? AND password = SHA2(?, 256)";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql);
        statement.setString(1, email.trim());
        statement.setString(2, password);

        ResultSet result = statement.executeQuery();
        if(!result.next()) return Optional.empty();
        return Optional.of(mapUser(result));
    }



    public User register(String firstName, String lastName, String username, String gender, LocalDate birthDate, String email, String password) throws SQLException {
        String sql = "INSERT INTO users (firstname, lastname, username, gender, birthdate, email, password) VALUES (?, ?, ?, ?, ?, ?, SHA2(?, 256))";
        PreparedStatement statement = MySQL.connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        statement.setString(1, firstName.trim());
        statement.setString(2, lastName.trim());
        statement.setString(3, username.trim().toLowerCase());
        statement.setString(4, gender);
        statement.setObject(5, birthDate);
        statement.setString(6, email.trim().toLowerCase());
        statement.setString(7, password);
        statement.executeUpdate();

        ResultSet keys = statement.getGeneratedKeys();
        if(!keys.next()) throw new SQLException("Error: can't get new user id");
        return new User(keys.getInt(1), firstName.trim(), lastName.trim(), username.trim().toLowerCase(), gender, birthDate, email.trim().toLowerCase());
    }

    public Optional<User> findById(int id) throws SQLException {
        String sql = "SELECT id, firstname, lastname, username, gender, birthdate, email FROM users WHERE id=?";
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

    private String normalizeUsernamePart(String value) {
        if(value == null) return "";
        return value.toLowerCase().replaceAll("[^a-z0-9]", "");
    }


    private User mapUser(ResultSet result) throws SQLException {
        return new User(result.getInt("id"), result.getString("firstname"),
                result.getString("lastname"), result.getString("username"),
                result.getString("gender"), result.getObject("birthdate", LocalDate.class),
                result.getString("email"));
    }
}
