package org.example.javamessenger.controllers;

import org.example.javamessenger.MessengerApplication;
import org.example.javamessenger.NavigationState;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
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

public class FriendsController {
    @FXML private TextField searchField;
    @FXML private VBox friendsContainer;
    @FXML private Label friendCountLabel;
    @FXML private Label requestBadgeLabel;
    @FXML private Label errorLabel;

    private final SocialDao socialDao = new SocialDao();

    @FXML
    private void initialize() {
        loadFriends();
        loadRequestBadge();
    }

    private void loadFriends() {
        friendsContainer.getChildren().clear();
        errorLabel.setText("");
        try {
            List<User> friends = socialDao.getFriends(AuthSession.getCurrentUser().getId());
            friendCountLabel.setText(friends.size() == 1 ? "1 friend" : friends.size() + " friends");
            if(friends.isEmpty()) {
                Label emptyLabel = new Label("You have not added any friends yet.");
                emptyLabel.getStyleClass().add("search-empty");
                friendsContainer.getChildren().add(emptyLabel);
                return;
            }
            for(User friend : friends) friendsContainer.getChildren().add(createFriendRow(friend));
        } catch(SQLException exception) {
            errorLabel.setText("Your friends could not be loaded.");
            System.out.println("[Friends] " + exception.getMessage());
        }
    }

    private HBox createFriendRow(User user) {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("search-result-row");

        Label avatar = new Label(getInitials(user));
        avatar.getStyleClass().add("search-avatar");
        avatar.setStyle(user.getAvatarStyle());
        VBox information = new VBox(3);
        HBox.setHgrow(information, Priority.ALWAYS);
        HBox nameBox = new HBox(6);
        nameBox.setAlignment(Pos.CENTER_LEFT);
        Label name = new Label(user.getFullName());
        name.getStyleClass().add("search-result-name");
        nameBox.getChildren().add(name);
        if(user.isVerified()) {
            Label verified = new Label("✓");
            verified.getStyleClass().add("verified-badge");
            nameBox.getChildren().add(verified);
        }
        Label username = new Label("@" + user.getUsername());
        username.getStyleClass().add("search-result-username");
        information.getChildren().addAll(nameBox, username);
        avatar.setOnMouseClicked(event -> openConversation(user));
        information.setOnMouseClicked(event -> openConversation(user));

        Button messageButton = new Button("Message");
        messageButton.getStyleClass().add("message-button");
        messageButton.setOnAction(event -> openConversation(user));
        Button removeButton = new Button("Remove friend");
        removeButton.getStyleClass().addAll("friend-button", "remove-friend-button");
        removeButton.setOnAction(event -> removeFriend(user));

        MenuButton moreButton = new MenuButton("•••");
        moreButton.getStyleClass().add("more-button");
        MenuItem blockItem = new MenuItem("Block");
        blockItem.setOnAction(event -> block(user));
        moreButton.getItems().add(blockItem);
        row.getChildren().addAll(avatar, information, messageButton, removeButton, moreButton);
        return row;
    }

    private void removeFriend(User user) {
        try {
            socialDao.removeFriendship(AuthSession.getCurrentUser().getId(), user.getId());
            loadFriends();
        } catch(SQLException exception) {
            errorLabel.setText("This friend could not be removed.");
        }
    }

    private void block(User user) {
        try {
            socialDao.blockUser(AuthSession.getCurrentUser().getId(), user.getId());
            loadFriends();
        } catch(SQLException exception) {
            errorLabel.setText("This person could not be blocked.");
        }
    }

    private void openConversation(User user) {
        try {
            NavigationState.setSelectedUserId(user.getId());
            MessengerApplication.showPage("messenger-home.fxml", "Messenger", 1120, 720);
        } catch(IOException exception) {
            errorLabel.setText("Could not open this conversation.");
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

    private String getInitials(User user) {
        return (user.getFirstName().substring(0, 1) + user.getLastName().substring(0, 1)).toUpperCase();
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
    private void openBlocked() throws IOException {
        MessengerApplication.showPage("blocked.fxml", "Messenger | Blocked users", 1120, 760);
    }

    @FXML
    private void openSettings() throws IOException {
        MessengerApplication.showPage("settings.fxml", "Messenger | Settings", 1120, 760);
    }
}
