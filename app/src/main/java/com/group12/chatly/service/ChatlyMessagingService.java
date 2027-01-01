package com.group12.chatly.service;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.group12.chatly.MainActivity;
import com.group12.chatly.R;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.utils.ChatLockManager;
import com.group12.chatly.utils.ChatMuteManager;
import com.group12.chatly.ui.chat.ChatActivity;

import java.util.Map;

/**
 * Service to handle Firebase Cloud Messaging (FCM) messages and token refreshes.
 */
public class ChatlyMessagingService extends FirebaseMessagingService {

    private static final String TAG = "ChatlyMessagingService";
    public static final String CHANNEL_ID = "chatly_messages_channel";
    public static final String CHANNEL_NAME = "Chatly Messages";

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        Log.d(TAG, "Refreshed FCM token: " + token);
        sendRegistrationToServer(token);
    }

    /**
     * Persist or update token in Firestore for current logged-in user.
     */
    private void sendRegistrationToServer(String token) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(user.getUid())
                    .update("fcmToken", token)
                    .addOnSuccessListener(aVoid -> Log.d(TAG, "FCM token updated successfully in Firestore"))
                    .addOnFailureListener(e -> Log.e(TAG, "Failed to update FCM token in Firestore", e));
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        Log.d(TAG, "FCM message received from: " + remoteMessage.getFrom());
        // Tắt công tắc Notifications trong Profile thì bỏ qua luôn
        if (!getSharedPreferences("chatly_prefs", MODE_PRIVATE)
                .getBoolean("notifications_enabled", true)) return;

        String title = null;
        String body = null;

        // Check if message contains a notification payload
        if (remoteMessage.getNotification() != null) {
            title = remoteMessage.getNotification().getTitle();
            body = remoteMessage.getNotification().getBody();
        }

        // Check data payload (overrides or supplements notification)
        Map<String, String> data = remoteMessage.getData();
        if (data != null && !data.isEmpty()) {
            if (title == null && data.containsKey("title")) {
                title = data.get("title");
            }
            if (body == null && data.containsKey("body")) {
                body = data.get("body");
            }
        }

        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        String chatId = data == null ? null : data.get("chatId");
        if (chatId == null && me != null && data != null && data.get("senderId") != null) {
            chatId = ChatRepository.getDirectChatId(me.getUid(), data.get("senderId"));
        }
        if (chatId != null && chatId.equals(ChatActivity.activeChatId)) return;
        if (me != null) {
            if (ChatMuteManager.isMuted(this, me.getUid(), chatId)) return;
            if (ChatLockManager.isLocked(this, me.getUid(), chatId)) {
                title = getString(R.string.app_name);
                body = getString(R.string.notification_locked_message);
            }
        }

        if (title != null || body != null) {
            showNotification(title != null ? title : "Chatly", body != null ? body : "", data);
        }
    }

    private void showNotification(String title, String messageBody, Map<String, String> data) {
        Intent intent;
        String senderId = data != null ? data.get("senderId") : null;
        String chatId = data != null ? data.get("chatId") : null;
        if (ChatRepository.isGroupChatId(chatId)) {
            intent = new Intent(this, ChatActivity.class);
            intent.putExtra(ChatActivity.EXTRA_CHAT_ID, chatId);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        } else if (senderId != null) {
            intent = new Intent(this, ChatActivity.class);
            intent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, senderId);
            intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, data.get("senderName"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        } else {
            intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        }

        int flags = PendingIntent.FLAG_ONE_SHOT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                (int) System.currentTimeMillis(),
                intent,
                flags
        );

        Uri defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        NotificationCompat.Builder notificationBuilder =
                new NotificationCompat.Builder(this, CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle(title)
                        .setContentText(messageBody)
                        .setAutoCancel(true)
                        .setSound(defaultSoundUri)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setContentIntent(pendingIntent);

        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        if (notificationManager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription("Notifications for incoming messages and calls");
                notificationManager.createNotificationChannel(channel);
            }

            notificationManager.notify((int) System.currentTimeMillis(), notificationBuilder.build());
        }
    }
}

