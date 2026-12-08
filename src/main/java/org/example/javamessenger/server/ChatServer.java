package org.example.javamessenger.server;

import org.example.javamessenger.dao.MessageDao;
import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.database.MySQLConfig;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.SQLException;

public class ChatServer {
    public static final int DEFAULT_PORT = 5000;
    private final int port;
    private final ChatService chat = new ChatService();

    public ChatServer(int port) { this.port = port; }

    public void start() throws IOException {
        try(MessageDao messages = MessageDao.open(); ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Server started on port " + port);
            while(!Thread.currentThread().isInterrupted()) {
                Socket socket = serverSocket.accept();
                try {
                    Thread handlerThread = new Thread(new ClientHandler(socket, chat, messages), "chat-client-" + socket.getPort());
                    handlerThread.setDaemon(false);
                    handlerThread.start();
                } catch(IOException exception) {
                    socket.close();
                }
            }
        } catch(SQLException exception) {
            throw new IOException("Could not connect the chat server to the database.", exception);
        }
    }

    public static void main(String[] args) {
        try {
            MySQL.initialize(MySQLConfig.load());
            new ChatServer(DEFAULT_PORT).start();
        } catch(IOException | SQLException exception) {
            System.out.println("[Chat server] " + exception.getMessage());
        } finally {
            try { MySQL.closeConnection(); } catch(SQLException ignored) {}
        }
    }
}
