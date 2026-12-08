package org.example.javamessenger;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.example.javamessenger.database.MySQL;
import org.example.javamessenger.database.MySQLConfig;
import org.example.javamessenger.auth.AuthSession;
import org.example.javamessenger.auth.AuthToken;
import org.example.javamessenger.server.ChatServer;

import java.io.IOException;
import java.sql.SQLException;

public class MessengerApplication extends Application {
    private static Stage primaryStage;
    private static Thread embeddedServerThread;

    private static void closeFailedConnection() {
        try {
            MySQL.closeConnection();
        } catch(SQLException ignored) {}
    }

    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        stage.setMinWidth(860);
        stage.setMinHeight(620);
        try {
            connectDatabase(MySQLConfig.load());
        } catch(IOException | SQLException exception) {
            closeFailedConnection();
            showPage("mysql-setup.fxml", "Messenger | Database setup", 620, 520);
        }
        stage.show();
    }

    public static void connectDatabase(MySQLConfig config) throws SQLException, IOException {
        closeFailedConnection();
        try {
            MySQL.initialize(config);
            config.save();
            openMessenger();
        } catch(SQLException | IOException exception) {
            closeFailedConnection();
            throw exception;
        }
    }

    private static void openMessenger() throws IOException {
        startEmbeddedChatServer();
        var restoredUser = AuthToken.restoreSession();
        if(restoredUser.isPresent()) {
            AuthSession.setCurrentUser(restoredUser.get());
            showPage("messenger-home.fxml", "Messenger", 1120, 720);
        } else {
            showPage("login-page.fxml", "Messenger | Sign in", 1080, 700);
        }
    }

    private static void startEmbeddedChatServer() {
        if(embeddedServerThread != null) return;
        embeddedServerThread = new Thread(() -> {
            try { new ChatServer(ChatServer.DEFAULT_PORT).start(); }
            catch(IOException exception) {
                String message = exception.getMessage() == null ? "Could not start." : exception.getMessage();
                if(!message.toLowerCase().contains("address already in use")) System.out.println("[Embedded chat server] " + message);
            }
        }, "embedded-chat-server");
        embeddedServerThread.setDaemon(true);
        embeddedServerThread.start();
    }

    public static void showPage(String resource, String title, double width, double height) throws IOException {
        FXMLLoader loader = new FXMLLoader(MessengerApplication.class.getResource(resource));
        Scene scene = new Scene(loader.load(), width, height);
        primaryStage.setTitle(title);
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
    }

    @Override
    public void stop() throws Exception {
        MySQL.closeConnection();
    }
}
