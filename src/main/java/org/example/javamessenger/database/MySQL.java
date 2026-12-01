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
        String url = "jdbc:mysql://localhost:" + port + "/sys";
        connection = DriverManager.getConnection(url, username, password);
    }

    public static void InitDB() throws SQLException {
        try(Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE DATABASE IF NOT EXISTS java_messenger CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            statement.execute("USE java_messenger");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS users (" +
                    "id INT NOT NULL PRIMARY KEY AUTO_INCREMENT," +
                    "firstname VARCHAR(50) NOT NULL," +
                    "lastname VARCHAR(50) NOT NULL," +
                    "username VARCHAR(50) NOT NULL UNIQUE," +
                    "gender VARCHAR(20) NOT NULL," +
                    "birthdate DATE NOT NULL," +
                    "email VARCHAR(120) NOT NULL UNIQUE," +
                    "password VARCHAR(256) NOT NULL," +
                    "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP" +
                    ")");

            addColumnIfMissing(statement, "firstname", "VARCHAR(50) NULL");
            addColumnIfMissing(statement, "lastname", "VARCHAR(50) NULL");
            addColumnIfMissing(statement, "gender", "VARCHAR(20) NULL");
            addColumnIfMissing(statement, "birthdate", "DATE NULL");
            addColumnIfMissing(statement, "email", "VARCHAR(120) NULL");
            addUniqueIndexIfMissing(statement, "users", "ux_users_email", "email");

            statement.executeUpdate("CREATE TABLE IF NOT EXISTS auth_tokens (" +
                    "id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT," +
                    "user_id INT NOT NULL," +
                    "token VARCHAR(64) NOT NULL UNIQUE," +
                    "expires_at TIMESTAMP NOT NULL," +
                    "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                    "CONSTRAINT fk_auth_token_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE" +
                    ")");
        }
    }

    private static void addColumnIfMissing(Statement statement, String column, String definition) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='java_messenger' AND TABLE_NAME='users' AND COLUMN_NAME='" + column + "'";
        boolean missing;
        try (var result = statement.executeQuery(sql)) {
            result.next();
            missing = result.getInt(1) == 0;
        }
        if (missing) statement.executeUpdate("ALTER TABLE users ADD COLUMN " + column + " " + definition);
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
