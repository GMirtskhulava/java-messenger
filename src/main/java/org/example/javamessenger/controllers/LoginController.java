package org.example.javamessenger.controllers;

import org.example.javamessenger.MessengerApplication;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.auth.AuthToken;
import org.example.javamessenger.dao.UserDao;
import org.example.javamessenger.model.User;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

public class LoginController {
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    private final UserDao userDao = new UserDao();

    @FXML
    private void handleLogin() {
        errorLabel.setText("");
        String email = emailField.getText().trim();
        String password = passwordField.getText();
        if(email.isEmpty() || password.isEmpty()) {
            showError("Enter your email and password.");
            return;
        }
        if(!email.contains("@") || !email.contains(".")) {
            showError("Enter a valid email address.");
            return;
        }
        try {
            Optional<User> user = userDao.login(email, password);
            if(user.isEmpty()) {
                showError("Email or password is incorrect.");
                return;
            }
            AuthToken.create(user.get().getId());
            AuthSession.setCurrentUser(user.get());
            MessengerApplication.showPage("messenger-home.fxml", "Messenger", 1120, 720);
        } catch (SQLException | IOException exception) {
            showError("Could not sign in. Please try again.");
            System.out.println("[Login] " + exception.getMessage());
        }
    }

    @FXML
    private void openRegister() throws IOException {
        MessengerApplication.showPage("reg-page.fxml", "Messenger | Create account", 1080, 760);
    }

    private void showError(String message) { errorLabel.setText(message); }
}
