package org.example.javamessenger.client;

import org.example.javamessenger.model.Message;
import org.example.javamessenger.server.ChatServer;
import org.example.javamessenger.server.MessageProtocol;

import java.io.BufferedWriter;
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class ChatClient implements Closeable {
    private final Consumer<Message> messageListener;
    private final Consumer<String> statusListener;
    private Socket socket;
    private BufferedWriter out;
    private Thread listenerThread;

    public ChatClient(Consumer<Message> messageListener, Consumer<String> statusListener) {
        this.messageListener = messageListener;
        this.statusListener = statusListener;
    }

    public void connect(String authToken) throws IOException {
        IOException failure = null;
        for(int attempt = 0; attempt < 6; attempt++) {
            socket = new Socket();
            try {
                socket.connect(new InetSocketAddress("localhost", ChatServer.DEFAULT_PORT), 700);
                failure = null;
                break;
            } catch(IOException exception) {
                failure = exception;
                try { socket.close(); } catch(IOException ignored) {}
                try { Thread.sleep(200); } catch(InterruptedException interrupted) { Thread.currentThread().interrupt(); throw exception; }
            }
        }
        if(failure != null) throw failure;
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        listenerThread = new Thread(new ServerListener(in, messageListener, statusListener), "chat-server-listener");
        listenerThread.setDaemon(true);
        listenerThread.start();
        send("AUTH " + authToken);
    }

    public void requestHistory(int otherUserId) {
        requireConnected();
        send("HISTORY " + otherUserId);
    }

    public void sendMessage(int receiverId, String text) {
        requireConnected();
        send("SEND " + receiverId + " " + MessageProtocol.encodeText(text));
    }

    public void requestStatus(int userId) { requireConnected(); send("STATUS " + userId); }
    public void createGroup(String name, java.util.List<Integer> memberIds) {
        requireConnected();
        String members = memberIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        send("GROUPCREATE " + MessageProtocol.encodeText(name) + " " + members);
    }
    public void requestGroupHistory(int groupId) { requireConnected(); send("GROUPHISTORY " + groupId); }
    public void sendGroupMessage(int groupId, String text) { requireConnected(); send("GROUPSEND " + groupId + " " + MessageProtocol.encodeText(text)); }
    public void requestGroupStatus(int groupId) { requireConnected(); send("GROUPSTATUS " + groupId); }
    public void leaveGroup(int groupId) { requireConnected(); send("GROUPLEAVE " + groupId); }
    public void addGroupMembers(int groupId, java.util.List<Integer> memberIds) {
        requireConnected();
        String members = memberIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        send("GROUPADD " + groupId + " " + members);
    }
    public void react(long messageId, String reaction) { requireConnected(); send("REACT " + messageId + " " + reaction); }
    public void notifyUser(int userId) { requireConnected(); send("NOTIFY " + userId); }

    public boolean isConnected() { return socket != null && socket.isConnected() && !socket.isClosed(); }

    private void requireConnected() {
        if(!isConnected()) throw new IllegalStateException("The chat server is not connected.");
    }

    private synchronized void send(String line) {
        try {
            out.write(line);
            out.newLine();
            out.flush();
        } catch(IOException exception) {
            throw new IllegalStateException("Could not send data to the chat server.", exception);
        }
    }

    @Override
    public void close() {
        if(out != null) {
            try {
                send("QUIT");
            } catch(IllegalStateException ignored) {}
        }
        try {
            if(socket != null) socket.close();
        }
        catch(IOException ignored) {}
        if(listenerThread != null) listenerThread.interrupt();
    }
}
