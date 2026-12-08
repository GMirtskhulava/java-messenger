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

public class SearchController {
    @FXML private TextField searchField;
    @FXML private VBox resultsContainer;
    @FXML private Label resultTitleLabel;
    @FXML private Label errorLabel;
    @FXML private Label requestBadgeLabel;

    private final SocialDao socialDao = new SocialDao();

    @FXML
    private void initialize() {
        searchField.setText(NavigationState.getSearchText());
        loadRequestBadge();
        search();
    }

    @FXML
    private void search() {
        String searchText = searchField.getText() == null ? "" : searchField.getText().trim();
        NavigationState.setSearchText(searchText);
        resultTitleLabel.setText(searchText.isEmpty() ? "People you may know" : "Results for \"" + searchText + "\"");
        errorLabel.setText("");
        resultsContainer.getChildren().clear();
        try {
            List<User> users = socialDao.searchUsers(searchText, AuthSession.getCurrentUser().getId());
            if(users.isEmpty()) {
                Label emptyLabel = new Label("No people found.");
                emptyLabel.getStyleClass().add("search-empty");
                resultsContainer.getChildren().add(emptyLabel);
                return;
            }
            for(User user : users) resultsContainer.getChildren().add(createUserRow(user));
        } catch(SQLException exception) {
            errorLabel.setText("Search could not be completed.");
            System.out.println("[Search] " + exception.getMessage());
        }
    }

    private HBox createUserRow(User user) throws SQLException {
        int status = socialDao.getStatus(AuthSession.getCurrentUser().getId(), user.getId());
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
        boolean blocked = status == SocialDao.STATUS_BLOCKED_BY_ME || status == SocialDao.STATUS_BLOCKED_BY_USER;
        if(!blocked) {
            avatar.setOnMouseClicked(event -> openConversation(user));
            information.setOnMouseClicked(event -> openConversation(user));
        }

        Button messageButton = new Button("Message");
        messageButton.getStyleClass().add("message-button");
        messageButton.setOnAction(event -> openConversation(user));
        messageButton.setDisable(blocked);

        Button friendButton = createFriendButton(user, status);
        MenuButton moreButton = createMoreButton(user, status);
        row.getChildren().addAll(avatar, information, messageButton, friendButton, moreButton);
        return row;
    }

    private Button createFriendButton(User user, int status) {
        Button button = new Button();
        button.getStyleClass().add("friend-button");
        if(status == SocialDao.STATUS_NONE) {
            button.setText("Add friend");
            button.setOnAction(event -> changeFriendship(user, SocialDao.STATUS_NONE));
        } else if(status == SocialDao.STATUS_OUTGOING_PENDING) {
            button.setText("Pending");
            button.setDisable(true);
        } else if(status == SocialDao.STATUS_INCOMING_PENDING) {
            button.setText("Accept request");
            button.setOnAction(event -> changeFriendship(user, SocialDao.STATUS_INCOMING_PENDING));
        } else if(status == SocialDao.STATUS_FRIENDS) {
            button.setText("Remove friend");
            button.getStyleClass().add("remove-friend-button");
            button.setOnAction(event -> changeFriendship(user, SocialDao.STATUS_FRIENDS));
        } else if(status == SocialDao.STATUS_BLOCKED_BY_ME) {
            button.setText("Blocked");
            button.setDisable(true);
        } else {
            button.setText("Unavailable");
            button.setDisable(true);
        }
        return button;
    }

    private MenuButton createMoreButton(User user, int status) {
        MenuButton menuButton = new MenuButton("•••");
        menuButton.getStyleClass().add("more-button");
        MenuItem blockItem = new MenuItem(status == SocialDao.STATUS_BLOCKED_BY_ME ? "Unblock" : "Block");
        blockItem.setOnAction(event -> changeBlock(user, status == SocialDao.STATUS_BLOCKED_BY_ME));
        menuButton.getItems().add(blockItem);
        return menuButton;
    }

    private void changeFriendship(User user, int status) {
        try {
            int currentUserId = AuthSession.getCurrentUser().getId();
            if(status == SocialDao.STATUS_NONE) socialDao.sendRequest(currentUserId, user.getId());
            else if(status == SocialDao.STATUS_INCOMING_PENDING) socialDao.acceptRequest(currentUserId, user.getId());
            else if(status == SocialDao.STATUS_FRIENDS) socialDao.removeFriendship(currentUserId, user.getId());
            loadRequestBadge();
            search();
        } catch(SQLException exception) {
            errorLabel.setText("Friend request could not be updated.");
            System.out.println("[Friend request] " + exception.getMessage());
        }
    }

    private void changeBlock(User user, boolean unblock) {
        try {
            int currentUserId = AuthSession.getCurrentUser().getId();
            if(unblock) socialDao.unblockUser(currentUserId, user.getId());
            else socialDao.blockUser(currentUserId, user.getId());
            loadRequestBadge();
            search();
        } catch(SQLException exception) {
            errorLabel.setText("Block setting could not be updated.");
            System.out.println("[Block user] " + exception.getMessage());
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
    private void openBlocked() throws IOException {
        MessengerApplication.showPage("blocked.fxml", "Messenger | Blocked users", 1120, 760);
    }

    @FXML
    private void openSettings() throws IOException {
        MessengerApplication.showPage("settings.fxml", "Messenger | Settings", 1120, 760);
    }
}
