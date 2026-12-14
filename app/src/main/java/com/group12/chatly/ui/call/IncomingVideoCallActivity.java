package com.group12.chatly.ui.call;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.CallRepository;
import com.group12.chatly.ui.chat.ChatActivity;

public class IncomingVideoCallActivity extends AppCompatActivity {

    private ListenerRegistration callRoomListener;
    private String callRoomId;
    private String resolvedCallerName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // hiện trên màn hình khóa khi có cuộc gọi
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        setContentView(R.layout.activity_incoming_video_call);

        TextView chip = findViewById(R.id.tvCallingChip);

        callRoomId = getIntent().getStringExtra(CallControlHelper.EXTRA_CALL_ROOM_ID);
        String callerId = getIntent().getStringExtra("caller_id");
        String callerNameHint = getIntent().getStringExtra("caller_name");
        resolvedCallerName = callerNameHint;

        if (callerNameHint != null) {
            chip.setText(callerNameHint + " is calling...");
        }
        if (callerId != null) {
            FirebaseFirestore.getInstance()
                    .collection("users").document(callerId).get()
                    .addOnSuccessListener(doc -> {
                        User u = doc.toObject(User.class);
                        if (u != null && u.getDisplayName() != null) {
                            resolvedCallerName = u.getDisplayName();
                            chip.setText(resolvedCallerName + " is calling...");
                        }
                    });
        }

        findViewById(R.id.btnMinimize).setOnClickListener(v -> finish());
        findViewById(R.id.btnDecline).setOnClickListener(v -> {
            CallControlHelper.updateCallStatus(callRoomId, CallRepository.STATUS_REJECTED);
            finish();
        });
        findViewById(R.id.btnAccept).setOnClickListener(v -> {
            CallControlHelper.updateCallStatus(callRoomId, CallRepository.STATUS_CONNECTED);
            CallControlHelper.launchActiveCall(this, true, callRoomId, callerId, resolvedCallerName);
            finish();
        });
        findViewById(R.id.btnMessage).setOnClickListener(v -> {
            CallControlHelper.updateCallStatus(callRoomId, CallRepository.STATUS_REJECTED);
            if (!TextUtils.isEmpty(callerId)) {
                Intent chatIntent = new Intent(this, ChatActivity.class);
                chatIntent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, callerId);
                chatIntent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, resolvedCallerName);
                startActivity(chatIntent);
            }
            finish();
        });
        findViewById(R.id.btnRemind).setOnClickListener(v -> finish());

        callRoomListener = CallControlHelper.observeCallRoom(
                this, callRoomId, false, true, callerId, callerNameHint);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (callRoomListener != null) callRoomListener.remove();
    }
}