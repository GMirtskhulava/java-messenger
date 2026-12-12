package org.example.javamessenger;

import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.database.MySQLConfig;
import org.junit.jupiter.api.Assumptions;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public final class TestDatabase {
    private TestDatabase() {}

    public static Connection connect() {
        try {
            MySQLConfig config = getConfig();
            String port = config.getPort();
            try(Connection connection = DriverManager.getConnection("jdbc:mysql://localhost:" + port + "/sys", config.getUsername(), config.getPassword()); Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE DATABASE IF NOT EXISTS messenger_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            }
            Connection connection = DriverManager.getConnection("jdbc:mysql://localhost:" + port + "/messenger_test", config.getUsername(), config.getPassword());
            MySQL.connection = connection;
            createTables(connection);
            return connection;
        } catch(Exception exception) {
            Assumptions.assumeTrue(false, "messenger_test is unavailable: " + exception.getMessage());
            return null;
        }
    }

    private static MySQLConfig getConfig() throws Exception {
        String username = System.getenv("MESSENGER_TEST_USER");
        if(username == null || username.isBlank()) return MySQLConfig.load();
        String port = System.getenv().getOrDefault("MESSENGER_TEST_PORT", "3306");
        String password = System.getenv().getOrDefault("MESSENGER_TEST_PASSWORD", "");
        return new MySQLConfig(port, username, password);
    }

    private static void createTables(Connection connection) throws Exception {
        try(Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS users (id INT NOT NULL AUTO_INCREMENT, firstname VARCHAR(50) NOT NULL, lastname VARCHAR(50) NOT NULL, username VARCHAR(50) NOT NULL UNIQUE, gender VARCHAR(20) NOT NULL, birthdate DATE NOT NULL, email VARCHAR(120) NOT NULL UNIQUE, password VARCHAR(256) NOT NULL, show_online_status BOOLEAN NOT NULL DEFAULT TRUE, verified BOOLEAN NOT NULL DEFAULT FALSE, avatar_color VARCHAR(20) NOT NULL DEFAULT '#0866ff', avatar_gradient_end VARCHAR(20) NULL, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS auth_tokens (id BIGINT NOT NULL AUTO_INCREMENT, user_id INT NOT NULL, token VARCHAR(64) NOT NULL UNIQUE, expires_at TIMESTAMP NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS rooms (id INT NOT NULL AUTO_INCREMENT, name VARCHAR(30) NOT NULL UNIQUE, display_name VARCHAR(60) NULL, owner_id INT NULL, is_group BOOLEAN NOT NULL DEFAULT FALSE, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS messages (id BIGINT NOT NULL AUTO_INCREMENT, sender_id INT NOT NULL, room_id INT NULL, receiver_id INT NULL, text VARCHAR(500) NOT NULL, sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id), FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE, FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE, FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS group_members (room_id INT NOT NULL, user_id INT NOT NULL, joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (room_id, user_id), FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE, FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS message_reactions (message_id BIGINT NOT NULL, user_id INT NOT NULL, reaction VARCHAR(16) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (message_id, user_id), FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE, FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("INSERT IGNORE INTO rooms (name, is_group) VALUES ('general', FALSE)");
        }
    }

    public static void clear(Connection connection) throws Exception {
        try(Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM message_reactions");
            statement.executeUpdate("DELETE FROM group_members");
            statement.executeUpdate("DELETE FROM messages");
            statement.executeUpdate("DELETE FROM auth_tokens");
            statement.executeUpdate("DELETE FROM users");
            statement.executeUpdate("DELETE FROM rooms WHERE name<>'general'");
        }
    }
}
