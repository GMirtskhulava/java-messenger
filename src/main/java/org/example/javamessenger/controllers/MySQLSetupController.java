package org.example.javamessenger.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.example.javamessenger.MessengerApplication;
import org.example.javamessenger.database.MySQLConfig;

import java.io.IOException;
import java.sql.SQLException;

public class MySQLSetupController {
    @FXML private TextField portField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    @FXML
    private void connect() {
        String port = portField.getText().trim();
        String username = usernameField.getText().trim();
        if(port.isEmpty()) port = "3306";
        if(!isValidPort(port)) {
            errorLabel.setText("Enter a valid port from 1 to 65535.");
            return;
        }
        if(username.isEmpty()) {
            errorLabel.setText("Enter your MySQL username.");
            return;
        }
        errorLabel.setText("Connecting...");
        try {
            MessengerApplication.connectDatabase(new MySQLConfig(port, username, passwordField.getText()));
        } catch(SQLException exception) {
            errorLabel.setText("Could not connect to MySQL. Check your credentials.");
        } catch(IOException exception) {
            errorLabel.setText("Could not save the MySQL configuration.");
        }
    }

    private boolean isValidPort(String port) {
        try {
            int portNumber = Integer.parseInt(port);
            return portNumber >= 1 && portNumber <= 65535;
        } catch(NumberFormatException exception) {
            return false;
        }
    }
}
