package org.example.javamessenger.controllers;

import org.example.javamessenger.MessengerApplication;
import org.example.javamessenger.NavigationState;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.dao.SocialDao;
import org.example.javamessenger.model.User;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class BlockedController {
    @FXML private TextField searchField;
    @FXML private VBox blockedContainer;
    @FXML private Label blockedCountLabel;
    @FXML private Label requestBadgeLabel;
    @FXML private Label errorLabel;

    private final SocialDao socialDao = new SocialDao();

    @FXML
    private void initialize() {
        loadBlockedUsers();
        loadRequestBadge();
    }

    private void loadBlockedUsers() {
        blockedContainer.getChildren().clear();
        errorLabel.setText("");
        try {
            List<User> blockedUsers = socialDao.getBlockedUsers(AuthSession.getCurrentUser().getId());
            blockedCountLabel.setText(blockedUsers.size() == 1 ? "1 blocked user" : blockedUsers.size() + " blocked users");
            if(blockedUsers.isEmpty()) {
                Label emptyLabel = new Label("You have not blocked anyone.");
                emptyLabel.getStyleClass().add("search-empty");
                blockedContainer.getChildren().add(emptyLabel);
                return;
            }
            for(User user : blockedUsers) blockedContainer.getChildren().add(createBlockedRow(user));
        } catch(SQLException exception) {
            errorLabel.setText("Blocked users could not be loaded.");
            System.out.println("[Blocked users] " + exception.getMessage());
        }
    }

    private HBox createBlockedRow(User user) {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("search-result-row");
        Label avatar = new Label((user.getFirstName().substring(0, 1) + user.getLastName().substring(0, 1)).toUpperCase());
        avatar.getStyleClass().addAll("search-avatar", "blocked-avatar");
        avatar.setStyle(user.getAvatarStyle());

        VBox information = new VBox(3);
        HBox.setHgrow(information, Priority.ALWAYS);
        Label name = new Label(user.getFullName());
        name.getStyleClass().add("search-result-name");
        Label username = new Label("@" + user.getUsername() + " · Blocked");
        username.getStyleClass().add("search-result-username");
        information.getChildren().addAll(name, username);

        Button unblockButton = new Button("Unblock");
        unblockButton.getStyleClass().add("friend-button");
        unblockButton.setOnAction(event -> unblock(user));
        row.getChildren().addAll(avatar, information, unblockButton);
        return row;
    }

    private void unblock(User user) {
        try {
            socialDao.unblockUser(AuthSession.getCurrentUser().getId(), user.getId());
            loadBlockedUsers();
        } catch(SQLException exception) {
            errorLabel.setText("This person could not be unblocked.");
        }
    }

    private void loadRequestBadge() {
        try {
            int count = socialDao.countIncomingRequests(AuthSession.getCurrentUser().getId());
            requestBadgeLabel.setText("new");
            requestBadgeLabel.setVisible(count > 0);
            requestBadgeLabel.setManaged(count > 0);
        } catch(SQLException exception) {
            requestBadgeLabel.setVisible(false);
            requestBadgeLabel.setManaged(false);
        }
    }

    @FXML
    private void search() throws IOException {
        NavigationState.setSearchText(searchField.getText().trim());
        MessengerApplication.showPage("search.fxml", "Messenger | Search", 1120, 760);
    }

    @FXML
    private void openInbox() throws IOException {
        MessengerApplication.showPage("messenger-home.fxml", "Messenger", 1120, 720);
    }

    @FXML
    private void openFriendRequests() throws IOException {
        MessengerApplication.showPage("friend-requests.fxml", "Messenger | Friend requests", 1120, 760);
    }

    @FXML
    private void openFriends() throws IOException {
        MessengerApplication.showPage("friends.fxml", "Messenger | Friends", 1120, 760);
    }

    @FXML
    private void openSettings() throws IOException {
        MessengerApplication.showPage("settings.fxml", "Messenger | Settings", 1120, 760);
    }
}
