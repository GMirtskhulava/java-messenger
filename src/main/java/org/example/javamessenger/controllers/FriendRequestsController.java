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

public class FriendRequestsController {
    @FXML private TextField searchField;
    @FXML private VBox requestsContainer;
    @FXML private Label requestBadgeLabel;
    @FXML private Label requestCountLabel;
    @FXML private Label errorLabel;

    private final SocialDao socialDao = new SocialDao();

    @FXML
    private void initialize() {
        loadRequests();
    }

    private void loadRequests() {
        requestsContainer.getChildren().clear();
        errorLabel.setText("");
        try {
            int currentUserId = AuthSession.getCurrentUser().getId();
            List<User> requests = socialDao.getIncomingRequests(currentUserId);
            int count = requests.size();
            requestCountLabel.setText(count == 1 ? "1 new request" : count + " new requests");
            requestBadgeLabel.setText("new");
            requestBadgeLabel.setVisible(count > 0);
            requestBadgeLabel.setManaged(count > 0);
            if(requests.isEmpty()) {
                Label emptyLabel = new Label("You have no pending friend requests.");
                emptyLabel.getStyleClass().add("search-empty");
                requestsContainer.getChildren().add(emptyLabel);
                return;
            }
            for(User user : requests) requestsContainer.getChildren().add(createRequestRow(user));
        } catch(SQLException exception) {
            errorLabel.setText("Friend requests could not be loaded.");
            System.out.println("[Friend requests] " + exception.getMessage());
        }
    }

    private HBox createRequestRow(User user) {
        HBox row = new HBox(14);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("search-result-row");

        Label avatar = new Label((user.getFirstName().substring(0, 1) + user.getLastName().substring(0, 1)).toUpperCase());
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

        Button acceptButton = new Button("Accept");
        acceptButton.getStyleClass().add("friend-button");
        acceptButton.setOnAction(event -> accept(user));

        Button declineButton = new Button("Delete");
        declineButton.getStyleClass().addAll("friend-button", "remove-friend-button");
        declineButton.setOnAction(event -> decline(user));

        MenuButton moreButton = new MenuButton("•••");
        moreButton.getStyleClass().add("more-button");
        MenuItem blockItem = new MenuItem("Block");
        blockItem.setOnAction(event -> block(user));
        moreButton.getItems().add(blockItem);
        row.getChildren().addAll(avatar, information, messageButton, acceptButton, declineButton, moreButton);
        return row;
    }

    private void accept(User user) {
        try {
            socialDao.acceptRequest(AuthSession.getCurrentUser().getId(), user.getId());
            loadRequests();
        } catch(SQLException exception) {
            errorLabel.setText("The request could not be accepted.");
        }
    }

    private void decline(User user) {
        try {
            socialDao.removeFriendship(AuthSession.getCurrentUser().getId(), user.getId());
            loadRequests();
        } catch(SQLException exception) {
            errorLabel.setText("The request could not be removed.");
        }
    }

    private void block(User user) {
        try {
            socialDao.blockUser(AuthSession.getCurrentUser().getId(), user.getId());
            loadRequests();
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
    private void openFriends() throws IOException {
        MessengerApplication.showPage("friends.fxml", "Messenger | Friends", 1120, 760);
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
