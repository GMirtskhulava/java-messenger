package org.example.javamessenger.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class MySQL {
    private static String port = "3306";
    private static String username;
    private static String password;

    public static Connection connection;

    public static void initialize(MySQLConfig config) throws SQLException {
        setPort(config.getPort());
        setUsername(config.getUsername());
        setPassword(config.getPassword());

        ConnectToDatabase();
        InitDB();
    }

    public static void ConnectToDatabase() throws SQLException {
        connection = DriverManager.getConnection(databaseUrl("sys"), username, password);
    }

    public static Connection openConnection() throws SQLException {
        Connection newConnection = DriverManager.getConnection(databaseUrl("java_messenger"), username, password);
        return newConnection;
    }

    private static String databaseUrl(String database) {
        return "jdbc:mysql://localhost:" + port + "/" + database;
    }

    public static void InitDB() throws SQLException {
        try(Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE DATABASE IF NOT EXISTS java_messenger CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            statement.execute("USE java_messenger");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS users (id INT NOT NULL PRIMARY KEY AUTO_INCREMENT, firstname VARCHAR(50) NOT NULL, lastname VARCHAR(50) NOT NULL, username VARCHAR(50) NOT NULL UNIQUE, gender VARCHAR(20) NOT NULL, birthdate DATE NOT NULL, email VARCHAR(120) NOT NULL UNIQUE, password VARCHAR(256) NOT NULL, show_online_status BOOLEAN NOT NULL DEFAULT TRUE, verified BOOLEAN NOT NULL DEFAULT FALSE, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");

            addColumnIfMissing(statement, "firstname", "VARCHAR(50) NULL");
            addColumnIfMissing(statement, "lastname", "VARCHAR(50) NULL");
            addColumnIfMissing(statement, "gender", "VARCHAR(20) NULL");
            addColumnIfMissing(statement, "birthdate", "DATE NULL");
            addColumnIfMissing(statement, "email", "VARCHAR(120) NULL");
            addColumnIfMissing(statement, "show_online_status", "BOOLEAN NOT NULL DEFAULT TRUE");
            addColumnIfMissing(statement, "verified", "BOOLEAN NOT NULL DEFAULT FALSE");
            addColumnIfMissing(statement, "avatar_color", "VARCHAR(20) NOT NULL DEFAULT '#0866ff'");
            addColumnIfMissing(statement, "avatar_gradient_end", "VARCHAR(20) NULL");
            addUniqueIndexIfMissing(statement, "users", "ux_users_email", "email");

            statement.executeUpdate("CREATE TABLE IF NOT EXISTS auth_tokens (id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT, user_id INT NOT NULL, token VARCHAR(64) NOT NULL UNIQUE, expires_at TIMESTAMP NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, CONSTRAINT fk_auth_token_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS friends (id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT, user_id INT NOT NULL, friend_id INT NOT NULL, status VARCHAR(16) NOT NULL DEFAULT 'pending', created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE KEY ux_friend_request (user_id, friend_id), CONSTRAINT fk_friends_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, CONSTRAINT fk_friends_friend FOREIGN KEY (friend_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS blocks (id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT, blocker_id INT NOT NULL, blocked_id INT NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE KEY ux_block (blocker_id, blocked_id), CONSTRAINT fk_blocks_blocker FOREIGN KEY (blocker_id) REFERENCES users(id) ON DELETE CASCADE, CONSTRAINT fk_blocks_blocked FOREIGN KEY (blocked_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS rooms (id INT NOT NULL PRIMARY KEY AUTO_INCREMENT, name VARCHAR(30) NOT NULL UNIQUE, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            addColumnIfMissing(statement, "rooms", "display_name", "VARCHAR(60) NULL");
            addColumnIfMissing(statement, "rooms", "owner_id", "INT NULL");
            addColumnIfMissing(statement, "rooms", "is_group", "BOOLEAN NOT NULL DEFAULT FALSE");
            statement.executeUpdate("INSERT IGNORE INTO rooms (name) VALUES ('general')");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS messages (id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT, sender_id INT NOT NULL, room_id INT NULL, receiver_id INT NULL, text VARCHAR(500) NOT NULL, sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE, CONSTRAINT fk_messages_room FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE, CONSTRAINT fk_messages_receiver FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE, CONSTRAINT chk_message_destination CHECK ((room_id IS NULL) <> (receiver_id IS NULL)), INDEX ix_private_history (sender_id, receiver_id, sent_at))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS group_members (room_id INT NOT NULL, user_id INT NOT NULL, joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (room_id, user_id), CONSTRAINT fk_group_member_room FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE, CONSTRAINT fk_group_member_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS message_reactions (message_id BIGINT NOT NULL, user_id INT NOT NULL, reaction VARCHAR(16) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (message_id, user_id), CONSTRAINT fk_reaction_message FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE, CONSTRAINT fk_reaction_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE)");
        }
    }

    private static void addColumnIfMissing(Statement statement, String column, String definition) throws SQLException {
        addColumnIfMissing(statement, "users", column, definition);
    }

    private static void addColumnIfMissing(Statement statement, String table, String column, String definition) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='java_messenger' AND TABLE_NAME='" + table + "' AND COLUMN_NAME='" + column + "'";
        boolean missing;
        try (var result = statement.executeQuery(sql)) {
            result.next();
            missing = result.getInt(1) == 0;
        }
        if(missing) statement.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
    }

    private static void addUniqueIndexIfMissing(Statement statement, String table, String index, String column) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA='java_messenger' AND TABLE_NAME='" + table +  "' AND INDEX_NAME='" + index + "'";
        boolean missing;
        try(var result = statement.executeQuery(sql)) {
            result.next();
            missing = result.getInt(1) == 0;
        }
        if(missing) statement.executeUpdate("CREATE UNIQUE INDEX " + index + " ON " + table + "(" + column + ")");
    }

    public static void closeConnection() throws SQLException {
        if(connection != null && !connection.isClosed()) connection.close();
    }



    public static void setPort(String port) {
        MySQL.port = port == null || port.isEmpty() ? "3306" : port;
    }
    public static void setUsername(String username) {
        MySQL.username = username;
    }
    public static void setPassword(String password) {
        MySQL.password = password;
    }
}
