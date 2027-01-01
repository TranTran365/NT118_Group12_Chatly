package com.group12.chatly.ui.splash;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseUser;
import com.group12.chatly.MainActivity;
import com.group12.chatly.R;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.ui.auth.VerifyEmailActivity;
import com.group12.chatly.ui.call.IncomingCallActivity;
import com.group12.chatly.ui.call.IncomingVideoCallActivity;
import com.group12.chatly.ui.chat.ChatActivity;
import com.group12.chatly.ui.welcome.WelcomeActivity;

@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {
    private static final long SPLASH_DELAY_MS = 2000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            AuthRepository authRepository = AuthRepository.getInstance();
            if (authRepository.isUserLoggedIn()) {
                FirebaseUser currentUser = authRepository.getCurrentUser();
                if (currentUser != null && !currentUser.isEmailVerified()
                        && currentUser.getProviderData().stream().anyMatch(p -> "password".equals(p.getProviderId()))) {
                    Intent intent = new Intent(this, VerifyEmailActivity.class);
                    intent.putExtra(VerifyEmailActivity.EXTRA_EMAIL, currentUser.getEmail());
                    startActivity(intent);
                } else {
                    Intent notificationIntent = buildNotificationIntent();
                    startActivity(notificationIntent != null
                            ? notificationIntent : new Intent(this, MainActivity.class));
                }
            } else {
                startActivity(new Intent(this, WelcomeActivity.class));
            }
            finish();
        }, SPLASH_DELAY_MS);
    }

    private Intent buildNotificationIntent() {
        Intent source = getIntent();
        String type = source.getStringExtra("type");
        if ("CALL_VOICE".equals(type) || "CALL_VIDEO".equals(type)) {
            Intent callIntent = new Intent(this, "CALL_VIDEO".equals(type)
                    ? IncomingVideoCallActivity.class : IncomingCallActivity.class);
            callIntent.putExtra("call_room_id", source.getStringExtra("callRoomId"));
            callIntent.putExtra("caller_id", source.getStringExtra("callerId"));
            callIntent.putExtra("caller_name", source.getStringExtra("callerName"));
            return callIntent;
        }

        String chatId = source.getStringExtra("chatId");
        String senderId = source.getStringExtra("senderId");
        if (chatId == null || chatId.isEmpty() || senderId == null || senderId.isEmpty()) return null;

        boolean isGroup = "GROUP".equals(source.getStringExtra("chatType"));
        Intent chatIntent = new Intent(this, ChatActivity.class);
        chatIntent.putExtra(ChatActivity.EXTRA_CHAT_ID, chatId);
        chatIntent.putExtra(ChatActivity.EXTRA_IS_GROUP, isGroup);
        if (isGroup) {
            chatIntent.putExtra(ChatActivity.EXTRA_GROUP_NAME, source.getStringExtra("groupName"));
        } else {
            chatIntent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, senderId);
            chatIntent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, source.getStringExtra("senderName"));
        }
        return chatIntent;
    }
}
