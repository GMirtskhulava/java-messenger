package org.example.javamessenger.server;

public interface Recipient {
    int getUserId();
    void send(String line);
}
