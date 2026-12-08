package org.example.javamessenger.controllers;

import org.example.javamessenger.MessengerApplication;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ColorPicker;
import javafx.scene.paint.Color;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.dao.UserDao;
import org.example.javamessenger.model.User;

import java.io.IOException;
import java.sql.SQLException;

public class SettingsController {
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField usernameField;
    @FXML private TextField emailField;
    @FXML private CheckBox onlineStatusField;
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label profileMessageLabel;
    @FXML private Label passwordMessageLabel;
    @FXML private Label verifiedStateLabel;
    @FXML private Button verifiedButton;
    @FXML private ColorPicker avatarColorField;
    @FXML private ColorPicker avatarGradientField;

    private final UserDao userDao = new UserDao();

    @FXML
    private void initialize() {
        User user = AuthSession.getCurrentUser();
        if(user == null) return;
        firstNameField.setText(user.getFirstName());
        lastNameField.setText(user.getLastName());
        usernameField.setText(user.getUsername());
        emailField.setText(user.getEmail());
        onlineStatusField.setSelected(user.isShowOnlineStatus());
        avatarColorField.setValue(Color.web(user.getAvatarColor()));
        avatarGradientField.setValue(Color.web(user.getAvatarGradientEnd() == null ? "#a033ff" : user.getAvatarGradientEnd()));
        avatarGradientField.setDisable(!user.isVerified());
        if(user.isVerified()) {
            verifiedStateLabel.setText("Your profile is Meta Verified.");
            verifiedButton.setText("Verified");
            verifiedButton.setDisable(true);
        }
    }

    @FXML
    private void saveProfile() {
        profileMessageLabel.getStyleClass().remove("success-label");
        profileMessageLabel.setText("");
        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String error = validateProfile(firstName, lastName, username, email);
        if(error != null) {
            profileMessageLabel.setText(error);
            return;
        }
        try {
            userDao.updateProfile(AuthSession.getCurrentUser(), firstName, lastName, username, email, onlineStatusField.isSelected());
            userDao.updateAvatar(AuthSession.getCurrentUser(), toHex(avatarColorField.getValue()), toHex(avatarGradientField.getValue()));
            showSuccess(profileMessageLabel, "New settings Saved");

        } catch(SQLException exception) {
            String databaseMessage = exception.getMessage() == null ? "" : exception.getMessage().toLowerCase();
            profileMessageLabel.setText(databaseMessage.contains("username") ? "That username is already taken." : databaseMessage.contains("email") ? "That email is already in use." : "Could not save your changes.");
            System.out.println("[Settings] " + exception.getMessage());
        }
    }

    private String toHex(Color color) {
        return String.format("#%02x%02x%02x", Math.round(color.getRed() * 255), Math.round(color.getGreen() * 255), Math.round(color.getBlue() * 255));
    }

    @FXML
    private void changePassword() {
        passwordMessageLabel.getStyleClass().remove("success-label");
        passwordMessageLabel.setText("");
        String password = newPasswordField.getText();
        String error = validatePassword(password);
        if(error != null) {
            passwordMessageLabel.setText(error);
            return;
        }
        if(!password.equals(confirmPasswordField.getText())) {
            passwordMessageLabel.setText("Passwords do not match.");
            return;
        }
        try {
            userDao.changePassword(AuthSession.getCurrentUser().getId(), password);
            newPasswordField.clear();
            confirmPasswordField.clear();
            showSuccess(passwordMessageLabel, "Password changed successfully.");
        } catch(SQLException exception) {
            passwordMessageLabel.setText("Could not change your password.");
            System.out.println("[Settings] " + exception.getMessage());
        }
    }

    private String validateProfile(String firstName, String lastName, String username, String email) {
        if(firstName.length() < 2 || firstName.length() > 50) return "First name must be 2-50 characters.";
        if(lastName.length() < 2 || lastName.length() > 50) return "Last name must be 2-50 characters.";
        if(!isValidUsername(username)) return "Username may use 3-50 letters, numbers, dots, or underscores.";
        if(!isValidEmail(email)) return "Enter a valid email address.";
        return null;
    }



    private String validatePassword(String password) {
        if(password.length() < 8 || password.length() > 72) return "Password must be 8-72 characters.";
        boolean hasUppercase = false;
        boolean hasLowercase = false;
        boolean hasNumber = false;
        for(int i = 0; i < password.length(); i++) {
            char character = password.charAt(i);
            if(character >= 'A' && character <= 'Z') hasUppercase = true;
            if(character >= 'a' && character <= 'z') hasLowercase = true;
            if(character >= '0' && character <= '9') hasNumber = true;
        }
        if(!hasUppercase || !hasLowercase || !hasNumber) return "Use uppercase, lowercase, and a number.";
        return null;
    }

    private boolean isValidUsername(String username) {
        if(username.length() < 3 || username.length() > 50) return false;
        for(int i = 0; i < username.length(); i++) {
            char character = username.charAt(i);
            boolean isLetter = character >= 'A' && character <= 'Z' || character >= 'a' && character <= 'z';
            boolean isNumber = character >= '0' && character <= '9';
            if(!isLetter && !isNumber && character != '.' && character != '_') return false;
        }
        return true;
    }

    private boolean isValidEmail(String email) {
        if(email.isEmpty() || email.length() > 120) return false;
        int atPosition = -1;
        for(int i = 0; i < email.length(); i++) {
            char character = email.charAt(i);
            if(Character.isWhitespace(character)) return false;
            if(character == '@') {
                if(atPosition != -1) return false;
                atPosition = i;
            }
        }
        if(atPosition <= 0 || atPosition == email.length() - 1) return false;
        int dotPosition = email.indexOf('.', atPosition + 1);
        return dotPosition > atPosition + 1 && dotPosition < email.length() - 1;
    }

    private void showSuccess(Label label, String message) {
        if(!label.getStyleClass().contains("success-label")) label.getStyleClass().add("success-label");
        label.setText(message);
    }

    @FXML
    private void openVerified() throws IOException {
        MessengerApplication.showPage("verified-invoice.fxml", "Messenger | Meta Verified", 1120, 760);
    }

    @FXML
    private void goBack() throws IOException {
        MessengerApplication.showPage("messenger-home.fxml", "Messenger", 1120, 720);
    }
}
