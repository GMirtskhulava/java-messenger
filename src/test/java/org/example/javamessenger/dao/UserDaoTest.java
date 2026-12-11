package org.example.javamessenger.dao;

import org.example.javamessenger.TestDatabase;
import org.example.javamessenger.model.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class UserDaoTest {
    private Connection connection;
    private UserDao users;

    @BeforeEach
    void setUp() throws Exception {
        connection = TestDatabase.connect();
        TestDatabase.clear(connection);
        users = new UserDao();
    }

    @AfterEach
    void close() throws Exception {
        if(connection != null) connection.close();
    }

    @Test
    void registerReturnsUserWithId() throws Exception {
        User user = register("gio", "gio@test.ge", "Password1");
        assertTrue(user.getId() > 0);
        assertEquals("gio", user.getUsername());
    }

    @Test
    void duplicateUsernameThrowsSQLException() throws Exception {
        register("gio", "first@test.ge", "Password1");
        assertThrows(SQLException.class, () -> register("gio", "second@test.ge", "Password1"));
    }

    @Test
    void findByIdOfUnknownUserReturnsEmpty() throws Exception {
        assertTrue(users.findById(999999).isEmpty());
    }

    @Test
    void loginWorksWithRightAndWrongPassword() throws Exception {
        register("gio", "gio@test.ge", "Password1");
        assertTrue(users.login("gio@test.ge", "Password1").isPresent());
        assertTrue(users.login("gio@test.ge", "wrong").isEmpty());
    }

    private User register(String username, String email, String password) throws Exception {
        return users.register("Giorgi", "Test", username, "Male", LocalDate.of(2000, 1, 1), email, password);
    }
}
