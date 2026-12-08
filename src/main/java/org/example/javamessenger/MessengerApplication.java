package org.example.javamessenger;

import javafx.application.Application;
import javafx.application.Platform;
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
    private boolean mysqlLoaded = false;
    private static Stage primaryStage;
    private static Thread embeddedServerThread;

    @Override
    public void init() {
        while(!mysqlLoaded) {
            try {
                MySQL.initialize(MySQLConfig.load());
                mysqlLoaded = true;
            } catch (SQLException exception) {
                System.out.println("[MySQL Init/ERR]\t" + exception.getMessage());
                closeFailedConnection();
                try {
                    MySQLConfig.deleteSaved();
                    System.out.println("[MySQLConfig/Setup] Connection failed. Enter the MySQL credentials again.");
                } catch (IOException deleteException) {
                    System.out.println("[MySQLConfig/Error] Could not reset MySQL configuration: " + deleteException.getMessage());
                    return;
                }
            } catch (IOException exception) {
                System.out.println("[MySQL Init/-IO]\t" + exception.getMessage());
                return;
            }
        }
    }

    private void closeFailedConnection() {
        try {
            MySQL.closeConnection();
        } catch (SQLException exception) {
            System.out.println("[MySQL Close/ERR]\t" + exception.getMessage());
        }
    }

    @Override
    public void start(Stage stage) throws IOException {
        if(!mysqlLoaded) {
            System.out.println("[Application/STOP] MySQL was not loaded. Application stopped.");
            Platform.exit();
            return;
        }

        primaryStage = stage;
        startEmbeddedChatServer();
        var restoredUser = AuthToken.restoreSession();
        if (restoredUser.isPresent()) {
            AuthSession.setCurrentUser(restoredUser.get());
            showPage("messenger-home.fxml", "Messenger", 1120, 720);
        } else {
            showPage("login-page.fxml", "Messenger | Sign in", 1080, 700);
        }
        stage.setMinWidth(860);
        stage.setMinHeight(620);
        stage.show();
    }

    private void startEmbeddedChatServer() {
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
