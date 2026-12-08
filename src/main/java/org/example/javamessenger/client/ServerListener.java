package org.example.javamessenger.client;

import org.example.javamessenger.model.Message;
import org.example.javamessenger.server.MessageProtocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.function.Consumer;

public class ServerListener implements Runnable {
    private final BufferedReader in;
    private final Consumer<Message> messageListener;
    private final Consumer<String> statusListener;

    public ServerListener(BufferedReader in, Consumer<Message> messageListener, Consumer<String> statusListener) {
        this.in = in;
        this.messageListener = messageListener;
        this.statusListener = statusListener;
    }

    @Override
    public void run() {
        try {
            String line;
            while((line = in.readLine()) != null) {
                if(line.startsWith("MESSAGE ")) messageListener.accept(MessageProtocol.decodeMessage(line));
                else statusListener.accept(line);
            }
            statusListener.accept("ERROR Disconnected from chat server");
        } catch(IOException exception) {
            if(!Thread.currentThread().isInterrupted()) statusListener.accept("ERROR Disconnected from chat server");
        } catch(IllegalArgumentException exception) {
            statusListener.accept("ERROR Invalid response from chat server");
        }
    }
}
