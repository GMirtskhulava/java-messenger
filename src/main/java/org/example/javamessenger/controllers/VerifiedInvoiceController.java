package org.example.javamessenger.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import org.example.javamessenger.MessengerApplication;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.dao.UserDao;

import java.io.IOException;
import java.sql.SQLException;
import java.time.YearMonth;

public class VerifiedInvoiceController {
    @FXML private TextField cardNumberField;
    @FXML private TextField expiryField;
    @FXML private TextField cvvField;
    @FXML private TextField holderNameField;
    @FXML private Label errorLabel;
    @FXML private Label purchasedLabel;
    @FXML private Button purchaseButton;

    private final UserDao userDao = new UserDao();

    @FXML
    private void initialize() {
        if(AuthSession.getCurrentUser() != null && AuthSession.getCurrentUser().isVerified()) showPurchasedState();
    }

    @FXML
    private void purchase() {
        errorLabel.setText("");
        String error = validatePayment();
        if(error != null) {
            errorLabel.setText(error);
            return;
        }
        try {
            userDao.setVerified(AuthSession.getCurrentUser());
            cardNumberField.clear();
            expiryField.clear();
            cvvField.clear();
            holderNameField.clear();
            showPurchasedState();
        } catch(SQLException exception) {
            errorLabel.setText("Purchase could not be completed. Please try again.");
            System.out.println("[Meta Verified] " + exception.getMessage());
        }
    }

    private String validatePayment() {
        String cardNumber = cardNumberField.getText();
        if(cardNumber.isEmpty()) return "Enter card number!";
        if(cardNumber.length() < 13 || cardNumber.length() > 19) return "Card number must contain 13-19 digits.";
        for(int i = 0; i < cardNumber.length(); i++) {
            if(cardNumber.charAt(i) < '0' || cardNumber.charAt(i) > '9') return "Enter valid card number";
        }
        if(!passesLuhn(cardNumber)) return "Enter a valid card number.";

        if(holderNameField.getText().trim().length() < 3) return "Enter the cardholder name.";
        String expiry = expiryField.getText().trim();
        if(!isValidExpiryFormat(expiry)) return "Expiry date must use MM/YY.";
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiry.substring(3));
        if(YearMonth.of(year, month).isBefore(YearMonth.now())) return "This card has expired.";
        if(!isValidCvv(cvvField.getText().trim())) return "CVV must contain 3 or 4 digits.";
        return null;
    }

    private boolean isValidExpiryFormat(String expiry) {
        if(expiry.length() != 5 || expiry.charAt(2) != '/') return false;
        for(int i = 0; i < expiry.length(); i++) {
            if(i == 2) continue;
            if(expiry.charAt(i) < '0' || expiry.charAt(i) > '9') return false;
        }
        int month = (expiry.charAt(0) - '0') * 10 + expiry.charAt(1) - '0';
        return month >= 1 && month <= 12;
    }

    private boolean isValidCvv(String cvv) {
        if(cvv.length() != 3 && cvv.length() != 4) return false;
        for(int i = 0; i < cvv.length(); i++) {
            if(cvv.charAt(i) < '0' || cvv.charAt(i) > '9') return false;
        }
        return true;
    }

    private boolean passesLuhn(String number) {
        int sum = 0;
        boolean doubleDigit = false;
        for(int i = number.length() - 1; i >= 0; i--) {
            int digit = number.charAt(i) - '0';
            if(doubleDigit) {
                digit *= 2;
                if(digit > 9) digit -= 9;
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    private void showPurchasedState() {
        purchasedLabel.setText("Purchase completed! Your got verified status.");
        purchaseButton.setText("Purchased");
        purchaseButton.setDisable(true);
    }

    @FXML
    private void goBack() throws IOException {
        MessengerApplication.showPage("settings.fxml", "Messenger | Settings", 1120, 760);
    }

    @FXML
    private void goHome() throws IOException {
        MessengerApplication.showPage("messenger-home.fxml", "Messenger", 1120, 720);
    }
}
