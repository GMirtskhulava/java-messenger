package org.example.javamessenger.client;

import org.example.javamessenger.server.ChatServer;
import org.example.javamessenger.server.MessageProtocol;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;

public class AuthClient {
    public Optional<LoginResult> login(String email, String password) throws IOException {
        try(Socket socket = connect();
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            out.write("LOGIN " + MessageProtocol.encodeText(email) + " " + MessageProtocol.encodeText(password));
            out.newLine();
            out.flush();

            String response = in.readLine();
            if(response == null || response.startsWith("ERROR Invalid email or password")) return Optional.empty();
            String[] parts = response.split(" ", 5);
            if(parts.length != 5 || !"OK".equals(parts[0]) || !"LOGIN".equals(parts[1])) {
                throw new IOException("Invalid login response from the server.");
            }
            try {
                return Optional.of(new LoginResult(Integer.parseInt(parts[2]), parts[3], LocalDateTime.parse(parts[4])));
            } catch(IllegalArgumentException exception) {
                throw new IOException("Invalid login response from the server.", exception);
            }
        }
    }

    private Socket connect() throws IOException {
        IOException failure = null;
        for(int attempt = 0; attempt < 6; attempt++) {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress("localhost", ChatServer.DEFAULT_PORT), 700);
                return socket;
            } catch(IOException exception) {
                failure = exception;
                try { socket.close(); } catch(IOException ignored) {}
                try { Thread.sleep(200); }
                catch(InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw exception;
                }
            }
        }
        throw failure == null ? new IOException("Could not connect to the authentication server.") : failure;
    }

    public record LoginResult(int userId, String token, LocalDateTime expiresAt) {}
}
