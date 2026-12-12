package org.example.javamessenger.controllers;

import org.example.javamessenger.MessengerApplication;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.auth.AuthToken;
import org.example.javamessenger.client.AuthClient;
import org.example.javamessenger.dao.UserDao;
import org.example.javamessenger.exceptions.InvalidEmailException;
import org.example.javamessenger.exceptions.LoginOtherException;
import org.example.javamessenger.model.User;

import java.io.IOException;
import java.sql.SQLException;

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

        try {
            if(email.isEmpty() || password.isEmpty()) {
                throw new LoginOtherException("Fill all fields");
            }
            if(!email.contains("@") || !email.contains(".")) throw new InvalidEmailException("Email address isn't valid");

            var login = new AuthClient().login(email, password);
            if(login.isEmpty()) throw new InvalidEmailException("Invalid email or password");
            User user = userDao.findById(login.get().userId()).orElseThrow(() -> new SQLException("Auth user was not found."));

            AuthToken.saveIssuedToken(login.get().token(), login.get().expiresAt());
            AuthSession.setCurrentUser(user);
            MessengerApplication.showPage("messenger-home.fxml", "Messenger", 1120, 720);
        } catch (SQLException | IOException exception) {
            showError("Could not sign in. Please try again.");
            System.out.println("[Login] " + exception.getMessage());
        } catch (LoginOtherException e) {
            showError(e.getMessage());
            System.out.println("[Login-Exc]: " + e.getMessage());
        } catch (InvalidEmailException e) {
            showError(e.getMessage());
            System.out.println("[Login/Exc/Email]: " + e.getMessage());
        }
    }

    @FXML
    private void openRegister() throws IOException {
        MessengerApplication.showPage("reg-page.fxml", "Messenger | Create account", 1080, 760);
    }

    private void showError(String message) { errorLabel.setText(message); }
}
