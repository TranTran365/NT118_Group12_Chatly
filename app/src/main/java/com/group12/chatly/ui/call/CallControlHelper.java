package com.group12.chatly.ui.call;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.CallRepository;

/**
 * Helper centralizing AudioManager controls and Firestore call_rooms synchronization
 * across Call UI Activities.
 */
final class CallControlHelper {

    static final String EXTRA_CALL_ROOM_ID = "call_room_id";

    private CallControlHelper() {
    }

    static void setMicrophoneMute(@NonNull Context context, boolean muted) {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setMicrophoneMute(muted);
            }
        } catch (Exception ignored) {
        }
    }

    static void setSpeakerphoneOn(@NonNull Context context, boolean on) {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                am.setSpeakerphoneOn(on);
            }
        } catch (Exception ignored) {
        }
    }

    static void updateCallStatus(@Nullable String callRoomId, @NonNull String status) {
        if (TextUtils.isEmpty(callRoomId)) return;
        CallRepository.getInstance().updateCallStatus(callRoomId, status, null);
    }

    static void endCall(@Nullable String callRoomId, long durationSeconds) {
        if (TextUtils.isEmpty(callRoomId)) return;
        CallRepository.getInstance().endCall(callRoomId, durationSeconds, null);
    }

    @Nullable
    static ListenerRegistration observeCallRoom(@NonNull Activity activity,
                                                @Nullable String callRoomId,
                                                boolean isOutgoing,
                                                boolean isVideo,
                                                @Nullable String peerId,
                                                @Nullable String peerName) {
        if (TextUtils.isEmpty(callRoomId)) return null;
        return CallRepository.getInstance().listenCallStatus(callRoomId, new AuthCallback<String>() {
            @Override
            public void onSuccess(String status) {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (CallRepository.STATUS_ENDED.equals(status) || CallRepository.STATUS_REJECTED.equals(status)) {
                    activity.finish();
                } else if (isOutgoing && CallRepository.STATUS_CONNECTED.equals(status)) {
                    launchActiveCall(activity, isVideo, callRoomId, peerId, peerName);
                    activity.finish();
                }
            }

            @Override
            public void onFailure(String errorMessage) {
            }
        });
    }

    static void launchActiveCall(@NonNull Activity activity,
                                 boolean isVideo,
                                 @Nullable String callRoomId,
                                 @Nullable String peerId,
                                 @Nullable String peerName) {
        Intent intent = new Intent(activity, isVideo ? ActiveVideoCallActivity.class : ActiveCallActivity.class);
        if (!TextUtils.isEmpty(callRoomId)) intent.putExtra(EXTRA_CALL_ROOM_ID, callRoomId);
        if (!TextUtils.isEmpty(peerId)) intent.putExtra("peer_id", peerId);
        if (!TextUtils.isEmpty(peerName)) intent.putExtra("peer_name", peerName);
        activity.startActivity(intent);
    }
}
