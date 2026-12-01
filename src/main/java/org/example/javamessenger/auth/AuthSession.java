package org.example.javamessenger.auth;

import org.example.javamessenger.model.User;

public final class AuthSession {
    private static User currentUser;

    public static User getCurrentUser() { return currentUser; }
    public static void setCurrentUser(User user) { currentUser = user; }
    public static void clear() { currentUser = null; }
}
