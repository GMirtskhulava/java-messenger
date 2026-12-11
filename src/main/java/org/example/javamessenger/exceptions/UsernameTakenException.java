package org.example.javamessenger.exceptions;

public class UsernameTakenException extends Exception{
    public UsernameTakenException() {
        super("This username is already taken!");
    }
}