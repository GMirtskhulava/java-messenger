package org.example.javamessenger.database;

import org.example.javamessenger.utils.Serialization;

import java.io.IOException;
import java.io.Serial;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;

public class MySQLConfig implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private static final String CONFIG_FILE = "mysql.ser";

    private String port;
    private String username;
    private String password;


    public MySQLConfig(String username, String password) {
        this("3306", username, password);
    }
    public MySQLConfig(String port, String username, String password) {
        setPort(port);
        setUsername(username);
        setPassword(password);
    }


    public static MySQLConfig load() throws IOException {
        if(!Serialization.fileExists(CONFIG_FILE)) throw new IOException("MySQL configuration was not found.");
        MySQLConfig config;
        try {
            config = (MySQLConfig) Serialization.deserializeObject(CONFIG_FILE);
        } catch(ClassNotFoundException | ClassCastException exception) {
            throw new IOException("Could not read MySQL configuration.", exception);
        }
        if(!isValidPort(config.getPort()) || config.getUsername() == null || config.getUsername().isEmpty() || config.getPassword() == null) throw new IOException("MySQL configuration is invalid.");
        return config;
    }

    public void save() throws IOException {
        Serialization.serializeObject(this, CONFIG_FILE);
    }

    public static void deleteSaved() throws IOException {
        Files.deleteIfExists(Path.of("data", CONFIG_FILE));
    }


    private static boolean isValidPort(String port) {
        if(port == null || port.isEmpty()) return false;

        try {
            int portNumber = Integer.parseInt(port);
            return portNumber >= 1 && portNumber <= 65535;
        }
        catch(NumberFormatException exception) {
            return false;
        }
    }

    public String getPort() {
        return port == null || port.isEmpty() ? "3306" : port;
    }
    public void setPort(String port) {
        this.port = port == null || port.isEmpty() ? "3306" : port;
    }

    public String getUsername() {
        return username;
    }
    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }
    public void setPassword(String password) {
        this.password = password == null ? "" : password;
    }
}
