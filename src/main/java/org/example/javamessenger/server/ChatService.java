package org.example.javamessenger.server;

import java.util.HashMap;
import java.util.Map;
import java.util.Collection;

public class ChatService {
    private final Map<Integer, Recipient> online = new HashMap<>();

    public synchronized boolean addOnline(Recipient recipient) {
        if(online.containsKey(recipient.getUserId())) return false;
        online.put(recipient.getUserId(), recipient);
        return true;
    }

    public synchronized void removeOnline(int userId) {
        online.remove(userId);
    }

    public synchronized boolean isOnline(int userId) {
        return online.containsKey(userId);
    }

    public synchronized int countOnline(Collection<Integer> userIds) {
        int count = 0;
        for(int userId : userIds) if(online.containsKey(userId)) count++;
        return count;
    }

    public synchronized boolean sendPrivate(int userId, String line) {
        Recipient recipient = online.get(userId);
        if(recipient == null) return false;
        recipient.send(line);
        return true;
    }

    public synchronized void sendToUsers(Collection<Integer> userIds, String line) {
        for(int userId : userIds) {
            Recipient recipient = online.get(userId);
            if(recipient != null) recipient.send(line);
        }
    }

    public synchronized void broadcast(String line) {
        for(Recipient recipient : online.values()) recipient.send(line);
    }
}
