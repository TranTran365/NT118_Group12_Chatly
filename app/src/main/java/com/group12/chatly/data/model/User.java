package com.group12.chatly.data.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;

import java.io.Serializable;

/**
 * Data Model for User, mapped to Firestore collection "users".
 */
public class User implements Serializable {

    private String userId;
    private String displayName;
    private String displayNameLower;
    private String email;
    private String emailLower;
    private String phoneNumber;
    private String avatarUrl;
    private String bio;
    private boolean isOnline;
    private Timestamp lastSeen;
    @Exclude
    private String fcmToken;
    private boolean notificationsEnabled = true;
    private boolean darkModeEnabled;
    private Timestamp createdAt;

    /**
     * Required default public constructor for Firebase Firestore deserialization.
     */
    public User() {
    }

    public User(String userId, String displayName, String email) {
        this.userId = userId;
        setDisplayName(displayName);
        setEmail(email);
        this.phoneNumber = "";
        this.avatarUrl = "";
        this.bio = "Hey there! I am using Chatly.";
        this.isOnline = true;
        this.lastSeen = Timestamp.now();
        this.fcmToken = "";
        this.createdAt = Timestamp.now();
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
        this.displayNameLower = displayName != null ? displayName.toLowerCase().trim() : "";
    }

    public String getDisplayNameLower() {
        if (displayNameLower == null && displayName != null) {
            return displayName.toLowerCase().trim();
        }
        return displayNameLower != null ? displayNameLower : "";
    }

    public void setDisplayNameLower(String displayNameLower) {
        this.displayNameLower = displayNameLower;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
        this.emailLower = email != null ? email.toLowerCase().trim() : "";
    }

    public String getEmailLower() {
        if (emailLower == null && email != null) {
            return email.toLowerCase().trim();
        }
        return emailLower != null ? emailLower : "";
    }

    public void setEmailLower(String emailLower) {
        this.emailLower = emailLower;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    @com.google.firebase.firestore.PropertyName("isOnline")
    public boolean isOnline() {
        return isOnline;
    }

    @com.google.firebase.firestore.PropertyName("isOnline")
    public void setOnline(boolean online) {
        isOnline = online;
    }

    public Timestamp getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(Timestamp lastSeen) {
        this.lastSeen = lastSeen;
    }

    @Exclude
    public String getFcmToken() {
        return fcmToken;
    }

    @Exclude
    public void setFcmToken(String fcmToken) {
        this.fcmToken = fcmToken;
    }

    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public void setNotificationsEnabled(boolean notificationsEnabled) { this.notificationsEnabled = notificationsEnabled; }
    public boolean isDarkModeEnabled() { return darkModeEnabled; }
    public void setDarkModeEnabled(boolean darkModeEnabled) { this.darkModeEnabled = darkModeEnabled; }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
