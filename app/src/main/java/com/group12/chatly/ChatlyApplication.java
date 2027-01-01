package com.group12.chatly;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import androidx.appcompat.app.AppCompatDelegate;

import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.utils.FileUtils;
import com.group12.chatly.utils.AppLockManager;
import com.group12.chatly.service.ChatlyMessagingService;

/**
 * Chatly Application class.
 * Central entry point for initializing third-party SDKs (e.g., ZegoCloud Call UIKit)
 * and managing application-level resources and cache cleanup.
 */
public class ChatlyApplication extends Application {

    private static final String TAG = "ChatlyApplication";
    private static ChatlyApplication instance;

    @Override
    public void onCreate() {
        super.onCreate();
        SharedPreferences preferences = getSharedPreferences("chatly_prefs", MODE_PRIVATE);
        if (preferences.contains("dark_mode_enabled")) {
            AppCompatDelegate.setDefaultNightMode(preferences.getBoolean("dark_mode_enabled", false)
                    ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        }
        instance = this;
        AppLockManager.init(this);
        createNotificationChannel();

        // Initialize EmojiCompat
        com.group12.chatly.multimedia.EmojiHelper.initEmojiCompat(this);

        // Perform initial temporary cache cleanup on app launch
        try {
            FileUtils.cleanupOldTempFiles(this);
        } catch (Exception e) {
            Log.w(TAG, "Cache cleanup error on startup: " + e.getMessage());
        }

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            private int started;

            @Override public void onActivityStarted(android.app.Activity a) {
                if (started++ == 0) setOnline(true);
            }
            @Override public void onActivityStopped(android.app.Activity a) {
                if (--started == 0 && !a.isChangingConfigurations()) setOnline(false);
            }
            @Override public void onActivityCreated(android.app.Activity a, android.os.Bundle b) { }
            @Override public void onActivityResumed(android.app.Activity a) { }
            @Override public void onActivityPaused(android.app.Activity a) { }
            @Override public void onActivitySaveInstanceState(android.app.Activity a, android.os.Bundle b) { }
            @Override public void onActivityDestroyed(android.app.Activity a) { }

            private void setOnline(boolean online) {
                com.group12.chatly.data.repository.AuthRepository.getInstance().updateOnlineStatus(online);
            }
        });
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(
                ChatlyMessagingService.CHANNEL_ID,
                ChatlyMessagingService.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Notifications for incoming messages and calls");
        manager.createNotificationChannel(channel);
    }

    public static ChatlyApplication getInstance() {
        return instance;
    }

    /**
     * Initializes ZegoCloud call service for the authenticated user.
     *
     * @param userId   Current user's unique ID
     * @param userName Current user's display name
     */
    public void initCallService(String userId, String userName) {
        ZegoCallHelper.initZegoCallService(this, userId, userName);
    }

    /**
     * Uninitializes ZegoCloud call service on logout.
     */
    public void uninitCallService() {
        ZegoCallHelper.uninitZegoCallService();
    }
}

