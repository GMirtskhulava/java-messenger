package org.example.javamessenger.server;

import org.example.javamessenger.dao.MessageDao;
import org.example.javamessenger.model.Message;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

public class ClientHandler implements Runnable, Recipient {
    private final Socket socket;
    private final BufferedReader in;
    private final BufferedWriter out;
    private final ChatService chat;
    private final MessageDao messages;
    private int userId;

    public ClientHandler(Socket socket, ChatService chat, MessageDao messages) throws IOException {
        this.socket = socket;
        this.chat = chat;
        this.messages = messages;
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
    }

    @Override
    public void run() {
        try {
            String line;
            while((line = in.readLine()) != null) {
                if(line.isBlank()) continue;
                if(handle(line)) break;
            }
        } catch(IOException exception) {
            System.out.println("[Chat client disconnected] " + exception.getMessage());
        } finally {
            logout();
            try {
                socket.close();
            } catch(IOException ignored) {}
        }
    }

    private boolean handle(String line) {
        try {
            String[] command = line.split(" ", 3);
//            System.out.println(command));
            switch(command[0].toUpperCase()) {
                case "LOGIN" -> handleLogin(command);
                case "AUTH" -> handleAuth(command);
                case "HISTORY" -> handleHistory(command);
                case "SEND" -> handleSend(command);
                case "STATUS" -> handleStatus(command);
                case "GROUPCREATE" -> handleGroupCreate(command);
                case "GROUPHISTORY" -> handleGroupHistory(command);
                case "GROUPSEND" -> handleGroupSend(command);
                case "GROUPSTATUS" -> handleGroupStatus(command);
                case "GROUPLEAVE" -> handleGroupLeave(command);
                case "GROUPADD" -> handleGroupAdd(command);
                case "REACT" -> handleReact(command);
                case "NOTIFY" -> handleNotify(command);
                case "QUIT" -> { send("OK Bye!"); return true; }
                default -> send("ERROR Unknown command: " + command[0]);
            }
        } catch(IllegalArgumentException exception) {
            send("ERROR Invalid command data");
        } catch(SQLException exception) {
            send("ERROR Database error");
            System.out.println("[Chat database] " + exception.getMessage());
        }
        return false;
    }

    private void handleLogin(String[] command) throws SQLException {
        if(command.length != 3) {
            send("ERROR Usage: LOGIN <email> <password>");
            return;
        }
        String email = MessageProtocol.decodeText(command[1]).trim();
        String password = MessageProtocol.decodeText(command[2]);
        var issuedToken = messages.authenticateAndCreateToken(email, password);
        if(issuedToken.isEmpty()) {
            send("ERROR Invalid email or password");
            return;
        }
        var token = issuedToken.get();
        send("OK LOGIN " + token.userId() + " " + token.token() + " " + token.expiresAt());
    }

    private void handleAuth(String[] command) throws SQLException {
        if(command.length != 2) {
            send("ERROR Usage: AUTH <token>");
            return;
        }
        if(userId != 0) {
            send("ERROR Already authenticated");
            return;
        }
        OptionalInt authenticatedUserId = messages.findUserIdByAuthToken(command[1]);
        if(authenticatedUserId.isEmpty()) {
            send("ERROR Invalid or expired authentication token");
            return;
        }
        userId = authenticatedUserId.getAsInt();
        if(!chat.addOnline(this))         {
            userId = 0; send("ERROR This account is already connected");
            return;
        }
        send("OK AUTH");
        chat.broadcast("PRESENCE " + userId + " ONLINE");
    }

    private void handleHistory(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 2) {
            send("ERROR Usage: HISTORY <user-id>");
            return;
        }
        int otherUserId = Integer.parseInt(command[1]);
        for(Message message : messages.findPrivateHistory(userId, otherUserId, 20)) sendMessageWithReactions(message);
        send("OK HISTORY");
    }

    private void handleSend(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 3) {
            send("ERROR Usage: SEND <user-id> <message>");
            return;
        }
        int receiverId = Integer.parseInt(command[1]);
        if(receiverId == userId) {
            send("ERROR You cannot message yourself");
            return;
        }
        if(!messages.userExists(receiverId)) {
            send("ERROR User not found");
            return;
        }
        if(!messages.canMessage(userId, receiverId)) {
            send("ERROR Messaging is unavailable for this user");
            return;
        }
        String text = MessageProtocol.decodeText(command[2]);
        if(text.isBlank()) {
            send("ERROR Message cannot be empty");
            return;
        }
        if(text.length() > 500) {
            send("ERROR Message is too long (max 500)");
            return;
        }
        Message message = messages.savePrivateMessage(userId, receiverId, text);
        String response = MessageProtocol.encodeMessage(message);
        send(response);
        chat.sendPrivate(receiverId, response);
    }

    private void handleStatus(String[] command) {
        if(!authenticated()) return;
        if(command.length != 2) {
            send("ERROR Usage: STATUS <user-id>");
            return;
        }
        int requestedUserId = Integer.parseInt(command[1]);
        send("PRESENCE " + requestedUserId + " " + (chat.isOnline(requestedUserId) ? "ONLINE" : "OFFLINE"));
    }

    private void handleGroupCreate(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 3) {
            send("ERROR Usage: GROUPCREATE <name> <member-ids>");
            return;
        }
        String name = MessageProtocol.decodeText(command[1]).trim();
        if(name.length() < 2 || name.length() > 60) {
            send("ERROR Group name must be 2-60 characters");
            return;
        }
        List<Integer> memberIds = new ArrayList<>();
        for(String value : command[2].split(",")) {
            if(value.isBlank()) continue;
            int memberId = Integer.parseInt(value);
            if(memberId != userId && messages.userExists(memberId)) memberIds.add(memberId);
        }
        if(memberIds.isEmpty()) {
            send("ERROR Select at least one person");
            return;
        }
        var group = messages.createGroup(userId, name, memberIds);
        chat.sendToUsers(messages.findGroupMemberIds(group.getId()), "GROUP " + group.getId() + " " + MessageProtocol.encodeText(group.getName()) + " " + userId);
    }

    private void handleGroupHistory(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 2) { send("ERROR Usage: GROUPHISTORY <group-id>"); return; }
        int groupId = Integer.parseInt(command[1]);
        if(!messages.isGroupMember(groupId, userId)) { send("ERROR Group is unavailable"); return; }
        for(Message message : messages.findGroupHistory(groupId, 20)) sendMessageWithReactions(message);
        send("OK GROUPHISTORY");
    }

    private void handleGroupSend(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 3) { send("ERROR Usage: GROUPSEND <group-id> <message>"); return; }
        int groupId = Integer.parseInt(command[1]);
        if(!messages.isGroupMember(groupId, userId)) { send("ERROR Group is unavailable"); return; }
        String text = MessageProtocol.decodeText(command[2]);
        if(text.isBlank() || text.length() > 500) { send("ERROR Message must be 1-500 characters"); return; }
        Message message = messages.saveGroupMessage(userId, groupId, text);
        chat.sendToUsers(messages.findGroupMemberIds(groupId), MessageProtocol.encodeMessage(message));
    }

    private void handleGroupStatus(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 2) { send("ERROR Usage: GROUPSTATUS <group-id>"); return; }
        int groupId = Integer.parseInt(command[1]);
        if(!messages.isGroupMember(groupId, userId)) { send("ERROR Group is unavailable"); return; }
        sendGroupStatus(groupId, List.of(userId));
    }

    private void handleGroupLeave(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 2) { send("ERROR Usage: GROUPLEAVE <group-id>"); return; }
        int groupId = Integer.parseInt(command[1]);
        if(!messages.isGroupMember(groupId, userId)) { send("ERROR Group is unavailable"); return; }
        String displayName = messages.findUserDisplayName(userId);
        messages.leaveGroup(groupId, userId);
        send("GROUPLEFT " + groupId);
        List<Integer> remainingMemberIds = messages.findGroupMemberIds(groupId);
        Message notification = new Message(-1, Message.SYSTEM_SENDER_ID, "System", groupId, null, displayName + " left the group", LocalDateTime.now());
        chat.sendToUsers(remainingMemberIds, MessageProtocol.encodeMessage(notification));
        sendGroupStatus(groupId, remainingMemberIds);
    }

    private void handleGroupAdd(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 3) { send("ERROR Usage: GROUPADD <group-id> <member-ids>"); return; }
        int groupId = Integer.parseInt(command[1]);
        if(!messages.isGroupMember(groupId, userId)) { send("ERROR Group is unavailable"); return; }

        List<Integer> requestedIds = new ArrayList<>();
        for(String value : command[2].split(",")) {
            if(value.isBlank()) continue;
            int memberId = Integer.parseInt(value);
            if(memberId != userId && messages.userExists(memberId) && messages.canMessage(userId, memberId)) requestedIds.add(memberId);
        }
        List<Integer> addedIds = messages.addGroupMembers(groupId, requestedIds);
        if(addedIds.isEmpty()) { send("ERROR No new members were added"); return; }

        String groupName = messages.findGroupName(groupId);
        chat.sendToUsers(addedIds, "GROUP " + groupId + " " + MessageProtocol.encodeText(groupName) + " " + userId);

        String addedNames = addedIds.stream().map(id -> {
            try { return messages.findUserDisplayName(id); }
            catch(SQLException exception) { return "a user"; }
        }).collect(java.util.stream.Collectors.joining(", "));
        String actorName = messages.findUserDisplayName(userId);
        Message notification = new Message(-1, Message.SYSTEM_SENDER_ID, "System", groupId, null, actorName + " added " + addedNames + " to the group", LocalDateTime.now());
        List<Integer> memberIds = messages.findGroupMemberIds(groupId);
        chat.sendToUsers(memberIds, MessageProtocol.encodeMessage(notification));
        sendGroupStatus(groupId, memberIds);
    }

    private void sendGroupStatus(int groupId, List<Integer> recipients) throws SQLException {
        int total = messages.findGroupMemberIds(groupId).size();
        int online = chat.countOnline(messages.findVisibleGroupMemberIds(groupId));
        chat.sendToUsers(recipients, "GROUPSTATUS " + groupId + " " + online + " " + total);
    }

    private void handleReact(String[] command) throws SQLException {
        if(!authenticated()) return;
        if(command.length != 3) { send("ERROR Usage: REACT <message-id> <reaction>"); return; }
        long messageId = Long.parseLong(command[1]);
        String reaction = command[2];
        if(!List.of("heart", "like", "haha", "sad", "angry").contains(reaction)) { send("ERROR Unknown reaction"); return; }
        List<Integer> participants = messages.findMessageParticipantIds(messageId);
        if(!participants.contains(userId)) { send("ERROR Message is unavailable"); return; }
        messages.saveReaction(messageId, userId, reaction);
        chat.sendToUsers(participants, "REACTION " + messageId + " " + userId + " " + reaction);
    }

    private void handleNotify(String[] command) {
        if(!authenticated()) return;
        if(command.length != 2) { send("ERROR Usage: NOTIFY <user-id>"); return; }
        chat.sendPrivate(Integer.parseInt(command[1]), "REFRESH_BLOCK " + userId);
    }

    private void sendMessageWithReactions(Message message) throws SQLException {
        send(MessageProtocol.encodeMessage(message));
        for(String reaction : messages.findReactions(message.getId())) send("REACTION " + message.getId() + " " + reaction.replace(':', ' '));
    }

    private boolean authenticated() {
        if(userId != 0) return true;
        send("ERROR Please authenticate first");
        return false;
    }

    private void logout() {
        if(userId == 0) return;
        int loggedOutUserId = userId;
        chat.removeOnline(userId);
        userId = 0;
        chat.broadcast("PRESENCE " + loggedOutUserId + " OFFLINE");
    }

    @Override public int getUserId() { return userId; }
    @Override
    public synchronized void send(String line) {
        try {
            out.write(line);
            out.newLine();
            out.flush();
        } catch(IOException exception) {
            System.out.println("[Chat send error] " + exception.getMessage());
        }
    }
}
