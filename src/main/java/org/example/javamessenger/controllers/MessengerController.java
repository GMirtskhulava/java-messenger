package org.example.javamessenger.controllers;

import org.example.javamessenger.MessengerApplication;
import org.example.javamessenger.NavigationState;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.auth.AuthToken;
import org.example.javamessenger.client.ChatClient;
import org.example.javamessenger.dao.MessageDao;
import org.example.javamessenger.dao.SocialDao;
import org.example.javamessenger.dao.UserDao;
import org.example.javamessenger.model.*;

import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

public class MessengerController {
    @FXML private Label initialsLabel, nameLabel, usernameLabel, greetingLabel, verifiedBadgeLabel, onlineDotLabel;
    @FXML private Label requestBadgeLabel, conversationAvatarLabel, conversationNameLabel, conversationStatusLabel;
    @FXML private Label selectedUsernameLabel, selectedVerifiedLabel, connectionLabel, blockedNoticeLabel;
    @FXML private TextField searchField, messageField;
    @FXML private VBox conversationList, messagesContainer, welcomePane;
    @FXML private ScrollPane messageScrollPane;
    @FXML private Button sendButton, unblockButton, leaveChatButton, addMemberButton;
    @FXML private HBox blockedNoticeBox;

    private final UserDao userDao = new UserDao();
    private final SocialDao socialDao = new SocialDao();
    private final MessageDao messageDao = new MessageDao();
    private final Set<Integer> onlineUsers = new HashSet<>();
    private final Map<Long, Label> reactionLabels = new HashMap<>();
    private final Map<Long, Map<Integer, String>> messageReactions = new HashMap<>();
    private ChatClient chatClient;
    private User selectedUser;
    private GroupChat selectedGroup;
    private boolean authenticated;
    private String pendingGroupMessage;

    @FXML
    private void initialize() {
        User user = AuthSession.getCurrentUser();
        if(user == null) return;
        initialsLabel.setText(getInitials(user));
        initialsLabel.setStyle(user.getAvatarStyle());
        nameLabel.setText(user.getFullName());
        usernameLabel.setText("@" + user.getUsername());
        greetingLabel.setText("Welcome, " + user.getFirstName() + "!");
        verifiedBadgeLabel.setVisible(user.isVerified());
        verifiedBadgeLabel.setManaged(user.isVerified());
        onlineDotLabel.setVisible(user.isShowOnlineStatus());
        onlineDotLabel.setManaged(user.isShowOnlineStatus());
        loadRequestBadge(user.getId());
        int selectedId = NavigationState.takeSelectedUserId();
        if(selectedId != 0) try { openConversation(userDao.findById(selectedId).orElse(null)); } catch(SQLException ignored) {}
        loadConversationList();
        Optional<String> authToken = AuthToken.getCurrentToken();
        if(authToken.isPresent()) connectToChatServer(authToken.get());
        else updateServerEvent("ERROR Auth token is unavailable. Please sign in again.");
    }

    private void connectToChatServer(String authToken) {
        chatClient = new ChatClient(message -> Platform.runLater(() -> receiveMessage(message)), event -> Platform.runLater(() -> updateServerEvent(event)));
        Thread connector = new Thread(() -> {
            try { chatClient.connect(authToken); }
            catch(IOException exception) { Platform.runLater(() -> updateServerEvent("ERROR Cannot connect to localhost:5000. Start ChatServer first.")); }
        }, "chat-connector");
        connector.setDaemon(true);
        connector.start();
    }

    private void updateServerEvent(String event) {
        if(event.equals("OK AUTH")) {
            authenticated = true;
            connectionLabel.setText("Connected");
            connectionLabel.getStyleClass().remove("connection-error");
            updateComposerState();
            if(selectedUser != null) { messagesContainer.getChildren().clear(); chatClient.requestHistory(selectedUser.getId()); chatClient.requestStatus(selectedUser.getId()); }
            else if(selectedGroup != null) {
                chatClient.requestGroupHistory(selectedGroup.getId());
                chatClient.requestGroupStatus(selectedGroup.getId());
            }
        } else if(event.startsWith("PRESENCE ")) {
            String[] parts = event.split(" ");
            int userId = Integer.parseInt(parts[1]);
            if("ONLINE".equals(parts[2])) onlineUsers.add(userId); else onlineUsers.remove(userId);
            if(selectedUser != null && selectedUser.getId() == userId) updateDirectHeader();
            if(selectedGroup != null) chatClient.requestGroupStatus(selectedGroup.getId());
        } else if(event.startsWith("GROUPSTATUS ")) {
            String[] parts = event.split(" ");
            int groupId = Integer.parseInt(parts[1]);
            if(selectedGroup != null && selectedGroup.getId() == groupId) conversationStatusLabel.setText(parts[2] + " from " + parts[3] + " online");
        } else if(event.startsWith("GROUPLEFT ")) {
            int groupId = Integer.parseInt(event.substring("GROUPLEFT ".length()));
            if(selectedGroup != null && selectedGroup.getId() == groupId) closeConversation();
            loadConversationList();
        } else if(event.startsWith("REACTION ")) {
            String[] parts = event.split(" ", 4);
            showReaction(Long.parseLong(parts[1]), Integer.parseInt(parts[2]), parts[3]);
        } else if(event.startsWith("GROUP ")) {
            String[] parts = event.split(" ", 4);
            GroupChat group = new GroupChat(Integer.parseInt(parts[1]), org.example.javamessenger.server.MessageProtocol.decodeText(parts[2]));
            loadConversationList();
            if(Integer.parseInt(parts[3]) == AuthSession.getCurrentUser().getId()) {
                openGroup(group);
                if(pendingGroupMessage != null && !pendingGroupMessage.isBlank()) chatClient.sendGroupMessage(group.getId(), pendingGroupMessage);
                pendingGroupMessage = null;
            }
        } else if(event.startsWith("REFRESH_BLOCK ")) {
            loadConversationList();
            updateComposerState();
        } else if(event.startsWith("ERROR")) {
            connectionLabel.setText(event.substring(5).trim());
            if(!connectionLabel.getStyleClass().contains("connection-error")) connectionLabel.getStyleClass().add("connection-error");
            if(event.contains("connect") || event.contains("Disconnected")) authenticated = false;
            updateComposerState();
        }
    }

    private void receiveMessage(Message message) {
        User current = AuthSession.getCurrentUser();
        boolean belongs = selectedGroup != null && Objects.equals(message.getRoomId(), selectedGroup.getId())
            || selectedUser != null && message.isPrivate() && ((message.getSenderId() == current.getId() && message.getReceiverId() == selectedUser.getId()) || (message.getSenderId() == selectedUser.getId() && message.getReceiverId() == current.getId()));
        loadConversationList();
        if(belongs) addMessageBubble(message, message.getSenderId() == current.getId());
    }

    private void addMessageBubble(Message message, boolean mine) {
        if(message.isSystemNotification()) {
            Label notification = new Label(message.getText());
            notification.setWrapText(true);
            notification.setMaxWidth(Double.MAX_VALUE);
            notification.setAlignment(Pos.CENTER);
            notification.getStyleClass().add("system-notification");
            messagesContainer.getChildren().add(notification);
            Platform.runLater(() -> messageScrollPane.setVvalue(1.0));
            return;
        }
        User sender = findUser(message.getSenderId());
        Label avatar = new Label(sender == null ? "?" : getInitials(sender));
        avatar.getStyleClass().add("message-avatar");
        if(sender != null) avatar.setStyle(sender.getAvatarStyle());
        Label text = new Label(message.getText());
        text.setWrapText(true);
        text.setMaxWidth(390);
        text.getStyleClass().add(mine ? "message-bubble-mine" : "message-bubble-other");
        Label reactions = new Label();
        reactions.getStyleClass().add("message-reactions");
        reactionLabels.put(message.getId(), reactions);
        messageReactions.put(message.getId(), new LinkedHashMap<>());
        Label time = new Label(message.getSentAt().toLocalTime().withSecond(0).withNano(0).toString());
        time.getStyleClass().add("message-time");
        VBox bubble = new VBox(3, text, reactions, time);
        bubble.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        HBox row = new HBox(7);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        if(mine) row.getChildren().addAll(bubble, avatar); else row.getChildren().addAll(avatar, bubble);
        ContextMenu menu = new ContextMenu();
        addReactionItem(menu, "❤", "heart", message.getId()); addReactionItem(menu, "👍", "like", message.getId());
        addReactionItem(menu, "😂", "haha", message.getId()); addReactionItem(menu, "😢", "sad", message.getId()); addReactionItem(menu, "😡", "angry", message.getId());
        row.setOnMouseClicked(event -> { if(event.getButton() == MouseButton.SECONDARY) menu.show(row, event.getScreenX(), event.getScreenY()); });
        messagesContainer.getChildren().add(row);
        Platform.runLater(() -> messageScrollPane.setVvalue(1.0));
    }

    private void addReactionItem(ContextMenu menu, String icon, String reaction, long messageId) {
        MenuItem item = new MenuItem(icon + "  " + reaction);
        item.setOnAction(event -> { if(authenticated) chatClient.react(messageId, reaction); });
        menu.getItems().add(item);
    }

    private void showReaction(long messageId, int userId, String reaction) {
        Label label = reactionLabels.get(messageId);
        if(label == null) return;
        String icon = switch(reaction) { case "heart" -> "❤"; case "like" -> "👍"; case "haha" -> "😂"; case "sad" -> "😢"; default -> "😡"; };
        Map<Integer, String> values = messageReactions.computeIfAbsent(messageId, ignored -> new LinkedHashMap<>());
        values.put(userId, icon);
        label.setText(String.join("  ", values.values()));
    }

    private void loadConversationList() {
        User current = AuthSession.getCurrentUser();
        if(current == null) return;
        try {
            List<User> users = messageDao.findConversationUsers(current.getId());
            List<GroupChat> groups = messageDao.findGroupsForUser(current.getId());
            conversationList.getChildren().clear();
            if(selectedUser != null && users.stream().noneMatch(user -> user.getId() == selectedUser.getId())) users.add(0, selectedUser);
            for(GroupChat group : groups) conversationList.getChildren().add(createGroupRow(group));
            for(User user : users) conversationList.getChildren().add(createConversationRow(user));
            if(users.isEmpty() && groups.isEmpty()) { Label empty = new Label("Search for someone or create a group to start chatting."); empty.getStyleClass().add("conversation-empty"); conversationList.getChildren().add(empty); }
        } catch(SQLException exception) { System.out.println("[Conversations] " + exception.getMessage()); }
    }

    private HBox createConversationRow(User user) throws SQLException {
        Label avatar = new Label(getInitials(user)); avatar.getStyleClass().add("chat-avatar"); avatar.setStyle(user.getAvatarStyle());
        HBox nameLine = new HBox(5); nameLine.setAlignment(Pos.CENTER_LEFT);
        Label name = new Label(user.getFullName()); name.getStyleClass().add("chat-name"); nameLine.getChildren().add(name);
        if(user.isVerified()) { Label badge = new Label("✓"); badge.getStyleClass().add("verified-badge"); nameLine.getChildren().add(badge); }
        int status = socialDao.getStatus(AuthSession.getCurrentUser().getId(), user.getId());
        Label preview = new Label(status == SocialDao.STATUS_BLOCKED_BY_ME ? "You blocked this user" : status == SocialDao.STATUS_BLOCKED_BY_USER ? "This user is unavailable" : "@" + user.getUsername());
        preview.getStyleClass().add("chat-preview");
        VBox details = new VBox(4, nameLine, preview); HBox.setHgrow(details, Priority.ALWAYS);
        MenuButton more = new MenuButton("•••"); more.getStyleClass().add("chat-more-button");
        if(status == SocialDao.STATUS_BLOCKED_BY_ME) { MenuItem item = new MenuItem("Unblock"); item.setOnAction(event -> changeBlock(user, true)); more.getItems().add(item); }
        else if(status != SocialDao.STATUS_BLOCKED_BY_USER) { MenuItem item = new MenuItem("Block"); item.setOnAction(event -> changeBlock(user, false)); more.getItems().add(item); }
        HBox row = new HBox(12, avatar, details, more); row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add(selectedUser != null && selectedUser.getId() == user.getId() ? "conversation-active" : "conversation-row");
        row.setOnMouseClicked(event -> { if(!(event.getTarget() instanceof MenuButton)) openConversation(user); });
        return row;
    }

    private HBox createGroupRow(GroupChat group) {
        Label avatar = new Label("👥"); avatar.getStyleClass().addAll("chat-avatar", "group-avatar");
        Label name = new Label(group.getName()); name.getStyleClass().add("chat-name");
        Label preview = new Label("Group chat"); preview.getStyleClass().add("chat-preview");
        VBox details = new VBox(4, name, preview); HBox.setHgrow(details, Priority.ALWAYS);
        HBox row = new HBox(12, avatar, details); row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add(selectedGroup != null && selectedGroup.getId() == group.getId() ? "conversation-active" : "conversation-row");
        row.setOnMouseClicked(event -> openGroup(group));
        return row;
    }

    private void openConversation(User user) {
        if(user == null) return;
        selectedUser = user; selectedGroup = null;
        leaveChatButton.setVisible(false); leaveChatButton.setManaged(false);
        addMemberButton.setVisible(false); addMemberButton.setManaged(false);
        conversationAvatarLabel.setText(getInitials(user)); conversationAvatarLabel.setStyle(user.getAvatarStyle());
        conversationNameLabel.setText(user.getFullName() + (user.isVerified() ? "  ✓" : ""));
        showChatPane(); messagesContainer.getChildren().clear(); reactionLabels.clear(); messageReactions.clear();
        updateDirectHeader(); updateComposerState(); loadConversationList();
        if(authenticated) { chatClient.requestHistory(user.getId()); chatClient.requestStatus(user.getId()); }
    }

    private void openGroup(GroupChat group) {
        selectedGroup = group; selectedUser = null;
        leaveChatButton.setVisible(true); leaveChatButton.setManaged(true);
        addMemberButton.setVisible(true); addMemberButton.setManaged(true);
        conversationAvatarLabel.setText("👥"); conversationAvatarLabel.setStyle("");
        conversationNameLabel.setText(group.getName()); conversationStatusLabel.setText("Group chat");
        showChatPane(); messagesContainer.getChildren().clear(); reactionLabels.clear(); messageReactions.clear(); updateComposerState(); loadConversationList();
        if(authenticated) {
            chatClient.requestGroupHistory(group.getId());
            chatClient.requestGroupStatus(group.getId());
        }
    }

    @FXML
    private void addMember() {
        if(!authenticated || selectedGroup == null) return;
        try {
            Set<Integer> currentMemberIds = new HashSet<>(messageDao.findGroupMemberIds(selectedGroup.getId()));
            List<User> people = socialDao.searchUsers("", AuthSession.getCurrentUser().getId());
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Add group members");
            dialog.setHeaderText("Add people to " + selectedGroup.getName());
            ButtonType addButton = new ButtonType("Add", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, addButton);

            VBox choices = new VBox(7);
            Map<CheckBox, User> candidates = new LinkedHashMap<>();
            for(User person : people) {
                if(currentMemberIds.contains(person.getId())) continue;
                int status = socialDao.getStatus(AuthSession.getCurrentUser().getId(), person.getId());
                if(status == SocialDao.STATUS_BLOCKED_BY_ME || status == SocialDao.STATUS_BLOCKED_BY_USER) continue;
                CheckBox check = new CheckBox(person.getFullName() + "  @" + person.getUsername());
                candidates.put(check, person);
                choices.getChildren().add(check);
            }
            if(candidates.isEmpty()) choices.getChildren().add(new Label("There are no available people to add."));
            ScrollPane scroll = new ScrollPane(choices); scroll.setFitToWidth(true); scroll.setPrefHeight(280);
            dialog.getDialogPane().setContent(scroll);

            Optional<ButtonType> result = dialog.showAndWait();
            if(result.isPresent() && result.get() == addButton) {
                List<Integer> ids = candidates.entrySet().stream().filter(entry -> entry.getKey().isSelected()).map(entry -> entry.getValue().getId()).toList();
                if(ids.isEmpty()) connectionLabel.setText("Select at least one person to add.");
                else chatClient.addGroupMembers(selectedGroup.getId(), ids);
            }
        } catch(SQLException exception) {
            connectionLabel.setText("Could not load people for this group.");
        }
    }

    @FXML
    private void leaveChat() {
        if(!authenticated || selectedGroup == null) return;
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION, "Leave " + selectedGroup.getName() + "? You will no longer receive messages from this chat.", ButtonType.CANCEL, ButtonType.OK);
        confirmation.setTitle("Leave chat");
        confirmation.setHeaderText("Leave group chat");
        Optional<ButtonType> result = confirmation.showAndWait();
        if(result.isPresent() && result.get() == ButtonType.OK) chatClient.leaveGroup(selectedGroup.getId());
    }

    private void closeConversation() {
        selectedGroup = null; selectedUser = null;
        leaveChatButton.setVisible(false); leaveChatButton.setManaged(false);
        addMemberButton.setVisible(false); addMemberButton.setManaged(false);
        conversationAvatarLabel.setText("JM"); conversationAvatarLabel.setStyle("");
        conversationNameLabel.setText("Java Messenger"); conversationStatusLabel.setText("Select a conversation");
        messagesContainer.getChildren().clear(); reactionLabels.clear(); messageReactions.clear();
        messageScrollPane.setVisible(false); messageScrollPane.setManaged(false);
        welcomePane.setVisible(true); welcomePane.setManaged(true);
        updateComposerState();
    }

    private void showChatPane() { welcomePane.setVisible(false); welcomePane.setManaged(false); messageScrollPane.setVisible(true); messageScrollPane.setManaged(true); }
    private void updateDirectHeader() { if(selectedUser != null) conversationStatusLabel.setText(selectedUser.isShowOnlineStatus() && onlineUsers.contains(selectedUser.getId()) ? "Active now" : "@" + selectedUser.getUsername()); }

    private void updateComposerState() {
        int status = SocialDao.STATUS_NONE;
        if(selectedUser != null) try { status = socialDao.getStatus(AuthSession.getCurrentUser().getId(), selectedUser.getId()); } catch(SQLException ignored) {}
        boolean blocked = status == SocialDao.STATUS_BLOCKED_BY_ME || status == SocialDao.STATUS_BLOCKED_BY_USER;
        blockedNoticeBox.setVisible(blocked); blockedNoticeBox.setManaged(blocked);
        unblockButton.setVisible(status == SocialDao.STATUS_BLOCKED_BY_ME); unblockButton.setManaged(status == SocialDao.STATUS_BLOCKED_BY_ME);
        blockedNoticeLabel.setText(status == SocialDao.STATUS_BLOCKED_BY_ME ? "You blocked this user." : "This user is unavailable.");
        boolean enabled = authenticated && (selectedUser != null || selectedGroup != null) && !blocked;
        messageField.setDisable(!enabled); sendButton.setDisable(!enabled);
    }

    private void changeBlock(User user, boolean unblock) {
        try {
            if(unblock) socialDao.unblockUser(AuthSession.getCurrentUser().getId(), user.getId()); else socialDao.blockUser(AuthSession.getCurrentUser().getId(), user.getId());
            if(authenticated) chatClient.notifyUser(user.getId());
            loadConversationList(); if(selectedUser != null && selectedUser.getId() == user.getId()) updateComposerState();
        } catch(SQLException exception) { connectionLabel.setText("Could not update block setting."); }
    }

    @FXML private void unblockSelected() { if(selectedUser != null) changeBlock(selectedUser, true); }

    @FXML
    private void createGroup() {
        if(!authenticated) { connectionLabel.setText("Start ChatServer before creating a group."); return; }
        try {
            List<User> people = socialDao.searchUsers("", AuthSession.getCurrentUser().getId());
            Dialog<ButtonType> dialog = new Dialog<>(); dialog.setTitle("Create group chat");
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, new ButtonType("Create", ButtonBar.ButtonData.OK_DONE));
            TextField name = new TextField(); name.setPromptText("Group name");
            VBox choices = new VBox(7); Map<CheckBox, User> selected = new LinkedHashMap<>();
            for(User person : people) {
                int personStatus = socialDao.getStatus(AuthSession.getCurrentUser().getId(), person.getId());
                if(personStatus == SocialDao.STATUS_BLOCKED_BY_ME || personStatus == SocialDao.STATUS_BLOCKED_BY_USER) continue;
                CheckBox check = new CheckBox(person.getFullName() + "  @" + person.getUsername()); selected.put(check, person); choices.getChildren().add(check);
            }
            ScrollPane scroll = new ScrollPane(choices); scroll.setFitToWidth(true); scroll.setPrefHeight(280);
            TextField firstMessage = new TextField(); firstMessage.setPromptText("Write the first message");
            dialog.getDialogPane().setContent(new VBox(12, new Label("Group name"), name, new Label("Add people"), scroll, new Label("First message"), firstMessage));
            Optional<ButtonType> result = dialog.showAndWait();
            if(result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                List<Integer> ids = selected.entrySet().stream().filter(entry -> entry.getKey().isSelected()).map(entry -> entry.getValue().getId()).toList();
                if(name.getText().trim().length() >= 2 && !ids.isEmpty() && !firstMessage.getText().trim().isEmpty()) {
                    pendingGroupMessage = firstMessage.getText().trim();
                    chatClient.createGroup(name.getText().trim(), ids);
                }
                else connectionLabel.setText("Enter a group name, select at least one person, and write the first message.");
            }
        } catch(SQLException exception) { connectionLabel.setText("Could not load people for the group."); }
    }

    @FXML private void sendMessage() {
        if(!authenticated) return;
        String text = messageField.getText() == null ? "" : messageField.getText().trim();
        if(text.isEmpty()) return;
        if(text.length() > 500) { connectionLabel.setText("Messages can contain at most 500 characters."); return; }
        if(selectedGroup != null) chatClient.sendGroupMessage(selectedGroup.getId(), text); else if(selectedUser != null) chatClient.sendMessage(selectedUser.getId(), text);
        messageField.clear();
    }

    private User findUser(int id) { try { return userDao.findById(id).orElse(null); } catch(SQLException exception) { return null; } }
    private String getInitials(User user) { return (user.getFirstName().substring(0, 1) + user.getLastName().substring(0, 1)).toUpperCase(); }
    private void disconnectChat() { if(chatClient != null) chatClient.close(); }
    private void loadRequestBadge(int userId) { try { int count = socialDao.countIncomingRequests(userId); requestBadgeLabel.setText("new"); requestBadgeLabel.setVisible(count > 0); requestBadgeLabel.setManaged(count > 0); } catch(SQLException exception) { requestBadgeLabel.setVisible(false); requestBadgeLabel.setManaged(false); } }
    @FXML private void search() throws IOException { disconnectChat(); NavigationState.setSearchText(searchField.getText().trim()); MessengerApplication.showPage("search.fxml", "Messenger | Search", 1120, 760); }
    @FXML private void openFriendRequests() throws IOException { disconnectChat(); MessengerApplication.showPage("friend-requests.fxml", "Messenger | Friend requests", 1120, 760); }
    @FXML private void openFriends() throws IOException { disconnectChat(); MessengerApplication.showPage("friends.fxml", "Messenger | Friends", 1120, 760); }
    @FXML private void openBlocked() throws IOException { disconnectChat(); MessengerApplication.showPage("blocked.fxml", "Messenger | Blocked users", 1120, 760); }
    @FXML private void openSettings() throws IOException { disconnectChat(); MessengerApplication.showPage("settings.fxml", "Messenger | Settings", 1120, 760); }
    @FXML private void logout() throws IOException { disconnectChat(); AuthToken.logout(); MessengerApplication.showPage("login-page.fxml", "Messenger | Sign in", 1080, 700); }
}
