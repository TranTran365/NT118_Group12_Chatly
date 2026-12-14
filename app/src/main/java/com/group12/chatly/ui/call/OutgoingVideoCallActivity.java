package com.group12.chatly.ui.call;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.CallRepository;

public class OutgoingVideoCallActivity extends AppCompatActivity {

    private ListenerRegistration callRoomListener;
    private String callRoomId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_outgoing_video_call);

        TextView chip = findViewById(R.id.tvCallingChip);
        chip.setText("calling...");

        callRoomId = getIntent().getStringExtra(CallControlHelper.EXTRA_CALL_ROOM_ID);
        String calleeId = getIntent().getStringExtra("callee_id");
        String calleeNameHint = getIntent().getStringExtra("callee_name");

        if (calleeNameHint != null) {
            chip.setText("calling " + calleeNameHint + "...");
        }
        if (calleeId != null) {
            FirebaseFirestore.getInstance()
                    .collection("users").document(calleeId).get()
                    .addOnSuccessListener(doc -> {
                        User u = doc.toObject(User.class);
                        if (u != null && u.getDisplayName() != null) {
                            chip.setText("calling " + u.getDisplayName() + "...");
                        }
                    });
        }

        findViewById(R.id.btnMinimize).setOnClickListener(v -> finish());

        findViewById(R.id.btnMute).setOnClickListener(v -> {
            v.setSelected(!v.isSelected());
            CallControlHelper.setMicrophoneMute(this, v.isSelected());
        });
        findViewById(R.id.btnFlip).setOnClickListener(v -> {
            v.setSelected(!v.isSelected());
        });
        findViewById(R.id.btnCameraOff).setOnClickListener(v -> {
            v.setSelected(!v.isSelected());
        });

        findViewById(R.id.btnCancel).setOnClickListener(v -> {
            CallControlHelper.updateCallStatus(callRoomId, CallRepository.STATUS_ENDED);
            finish();
        });

        callRoomListener = CallControlHelper.observeCallRoom(
                this, callRoomId, true, true, calleeId, calleeNameHint);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (callRoomListener != null) callRoomListener.remove();
    }
}