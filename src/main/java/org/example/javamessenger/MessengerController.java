package org.example.javamessenger;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.auth.AuthToken;
import org.example.javamessenger.model.User;

import java.io.IOException;

public class MessengerController {
    @FXML private Label initialsLabel;
    @FXML private Label nameLabel;
    @FXML private Label usernameLabel;
    @FXML private Label greetingLabel;

    @FXML
    private void initialize() {
        User user = AuthSession.getCurrentUser();
        if(user == null) return;
        String initials = (user.getFirstName().substring(0, 1) + user.getLastName().substring(0, 1)).toUpperCase();
        initialsLabel.setText(initials);
        nameLabel.setText(user.getFullName());
        usernameLabel.setText("@" + user.getUsername());
        greetingLabel.setText("Welcome, " + user.getFirstName() + "!");
    }

    @FXML
    private void logout() throws IOException {
        AuthToken.logout();
        MessengerApplication.showPage("login-page.fxml", "Messenger | Sign in", 1080, 700);
    }
}
