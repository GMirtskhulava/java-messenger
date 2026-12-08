package org.example.javamessenger.model;

import java.time.LocalDate;

public class User {
    private int id;
    private String firstName;
    private String lastName;
    private String username;
    private String gender;
    private LocalDate birthDate;
    private String email;
    private boolean showOnlineStatus;
    private boolean verified;
    private String avatarColor;
    private String avatarGradientEnd;

    public User(int id, String firstName, String lastName, String username, String gender, LocalDate birthDate, String email) {
        this(id, firstName, lastName, username, gender, birthDate, email, true, false);
    }

    public User(int id, String firstName, String lastName, String username, String gender, LocalDate birthDate, String email, boolean showOnlineStatus, boolean verified) {
        this(id, firstName, lastName, username, gender, birthDate, email, showOnlineStatus, verified, "#0866ff", null);
    }

    public User(int id, String firstName, String lastName, String username, String gender, LocalDate birthDate, String email, boolean showOnlineStatus, boolean verified, String avatarColor, String avatarGradientEnd) {
        setId(id);
        setFirstName(firstName);
        setLastName(lastName);
        setUsername(username);
        setGender(gender);
        setBirthDate(birthDate);
        setEmail(email);
        setShowOnlineStatus(showOnlineStatus);
        setVerified(verified);
        setAvatarColor(avatarColor);
        setAvatarGradientEnd(avatarGradientEnd);
    }

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }
    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }
    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getFullName() {
        return getFirstName() + " " + getLastName();
    }


    public String getUsername() {
        return username;
    }
    public void setUsername(String username) {
        this.username = username;
    }

    public String getGender() {
        return gender;
    }
    public void setGender(String gender) {
        this.gender = gender;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }
    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getEmail() {
        return email;
    }
    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isShowOnlineStatus() {
        return showOnlineStatus;
    }
    public void setShowOnlineStatus(boolean showOnlineStatus) {
        this.showOnlineStatus = showOnlineStatus;
    }

    public boolean isVerified() {
        return verified;
    }
    public void setVerified(boolean verified) {
        this.verified = verified;
    }

    public String getAvatarColor() { return avatarColor; }
    public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor == null || avatarColor.isBlank() ? "#0866ff" : avatarColor; }
    public String getAvatarGradientEnd() { return avatarGradientEnd; }
    public void setAvatarGradientEnd(String avatarGradientEnd) { this.avatarGradientEnd = avatarGradientEnd == null || avatarGradientEnd.isBlank() ? null : avatarGradientEnd; }
    public String getAvatarStyle() {
        if(verified && avatarGradientEnd != null) return "-fx-background-color: linear-gradient(to bottom right, " + avatarColor + ", " + avatarGradientEnd + ");";
        return "-fx-background-color: " + avatarColor + ";";
    }
}
