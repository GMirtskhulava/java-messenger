package org.example.javamessenger.controllers;

import org.example.javamessenger.MessengerApplication;

import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.auth.AuthToken;
import org.example.javamessenger.client.AuthClient;
import org.example.javamessenger.dao.UserDao;
import org.example.javamessenger.exceptions.InvalidEmailException;
import org.example.javamessenger.exceptions.RegisterOtherException;
import org.example.javamessenger.exceptions.UsernameTakenException;
import org.example.javamessenger.model.User;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;

public class RegController {
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField usernameField;
    @FXML private ComboBox<String> genderField;
    @FXML private DatePicker birthDateField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField repeatPasswordField;
    @FXML private Label errorLabel;

    private final UserDao userDao = new UserDao();
    private boolean usernameEdited;

    @FXML
    private void initialize() {
        genderField.getItems().addAll("Male", "Female");
        firstNameField.textProperty().addListener((observable, oldValue, newValue) -> updateGeneratedUsername());
        lastNameField.textProperty().addListener((observable, oldValue, newValue) -> updateGeneratedUsername());
        usernameField.textProperty().addListener((observable, oldValue, newValue) -> {
            if(usernameField.isFocused()) usernameEdited = true;
        });
    }

    private void updateGeneratedUsername() {
        if(usernameEdited) return;
        try {
            usernameField.setText(userDao.generateUsername(firstNameField.getText(), lastNameField.getText()));
        } catch (SQLException exception) {
            usernameField.setText(simpleUsername());
        }
    }

    private String simpleUsername() {
        String value = (firstNameField.getText() + "." + lastNameField.getText()).toLowerCase();
        StringBuilder username = new StringBuilder();
        for(int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if(character >= 'a' && character <= 'z' || character >= '0' && character <= '9' || character == '.') username.append(character);
        }
        while(!username.isEmpty() && username.charAt(0) == '.') username.deleteCharAt(0);
        while(!username.isEmpty() && username.charAt(username.length() - 1) == '.') username.deleteCharAt(username.length() - 1);
        return username.isEmpty() ? "user" : username.toString();
    }

    @FXML
    private void handleRegister() {
        errorLabel.setText("");
        String validationError = validateForm();

        try {
            if(validationError != null) {
                throw new RegisterOtherException(validationError);
            }

            String email = emailField.getText().trim();
            String username = usernameField.getText().trim();
            if(userDao.emailExists(email)) throw new InvalidEmailException("Account with this email already exists.");

            if(userDao.usernameExists(username)) {
                throw new UsernameTakenException();
            }
            User user = userDao.register(firstNameField.getText(), lastNameField.getText(), username, genderField.getValue(), birthDateField.getValue(), email, passwordField.getText());

            var login = new AuthClient().login(email, passwordField.getText())
                    .orElseThrow(() -> new SQLException("The server could not authenticate the new account."));
            AuthToken.saveIssuedToken(login.token(), login.expiresAt());
            AuthSession.setCurrentUser(user);
            MessengerApplication.showPage("messenger-home.fxml", "Messenger", 1120, 720);
        } catch (SQLException | IOException exception) {
            errorLabel.setText("Could not create your account. Please try again.");
            System.out.println("[Register] " + exception.getMessage());

        } catch (RegisterOtherException | UsernameTakenException e) {
            System.out.println("[Reg/Exc]: " + e.getMessage());
            errorLabel.setText(e.getMessage());
        } catch (InvalidEmailException e) {
            System.out.println("[Reg/Exc/Email]: " + e.getMessage());
            errorLabel.setText(e.getMessage());
        }
    }

    private String validateForm() {
        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String password = passwordField.getText();

        if(firstName.length() < 2 || firstName.length() > 50) return "First name must be 2-50 characters.";
        if(lastName.length() < 2 || lastName.length() > 50) return "Last name must be 2-50 characters.";
        if(username.length() < 3 || username.length() > 50) return "Username may use 3-50 letters, numbers, dots, or underscores.";

        for(int i = 0; i < username.length(); i++) {
            char c = username.charAt(i);
            if((c < '0' || c > '9') && (c < 'A' || c > 'Z') && (c < 'a' || c > 'z') && c != '_' && c != '.')
                return "Invalid username symbols (Only a-z, A-Z, numbers, _ and .)";
        }

        if(genderField.getValue() == null) return "Choose your gender.";
        LocalDate birthDate = birthDateField.getValue();
        if(birthDate == null || !birthDate.isBefore(LocalDate.now())) return "Choose a valid birthdate.";
        if(birthDate.isAfter(LocalDate.now().minusYears(14))) return "You must be at least 14 years old.";
        if(!email.contains("@") || !email.contains(".") || email.length() > 120) return "Enter a valid email address.";
        if(password.length() < 8 || password.length() > 72) return "Password must be 8-72 characters.";

        boolean hasUppercase = false;
        boolean hasLowercase = false;
        boolean hasNumber = false;

        for(int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);

            if(c >= 'A' && c <= 'Z') hasUppercase = true;
            if(c >= 'a' && c <= 'z') hasLowercase = true;
            if(c >= '0' && c <= '9') hasNumber = true;
        }
        if(!hasUppercase || !hasLowercase || !hasNumber) {
            return "Password needs uppercase, lowercase, and a number.";
        }

        if(!password.equals(repeatPasswordField.getText())) return "Passwords do not match.";
        return null;
    }

    @FXML
    private void openLogin() throws IOException {
        MessengerApplication.showPage("login-page.fxml", "Messenger | Sign in", 1080, 700);
    }
}
