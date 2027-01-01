package com.group12.chatly.data.repository;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Repository managing RTC Audio/Video calls and Firestore call rooms.
 */
public class CallRepository {

    public static class IncomingCallInvitation {
        public final String callRoomId;
        public final String callerId;
        public final String callerName;
        public final String callType;

        public IncomingCallInvitation(@NonNull String callRoomId,
                                      @NonNull String callerId,
                                      @NonNull String callerName,
                                      @NonNull String callType) {
            this.callRoomId = callRoomId;
            this.callerId = callerId;
            this.callerName = callerName;
            this.callType = callType;
        }
    }

    public static final String COLLECTION_CALL_ROOMS = "call_rooms";

    public static final String CALL_TYPE_VOICE = "VOICE";
    public static final String CALL_TYPE_VIDEO = "VIDEO";

    public static final String STATUS_RINGING = "RINGING";
    public static final String STATUS_CONNECTED = "CONNECTED";
    public static final String STATUS_ENDED = "ENDED";
    public static final String STATUS_REJECTED = "REJECTED";

    private static volatile CallRepository instance;
    private final FirebaseFirestore firestore;

    public CallRepository(@NonNull FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public static CallRepository getInstance() {
        if (instance == null) {
            synchronized (CallRepository.class) {
                if (instance == null) {
                    instance = new CallRepository(FirebaseFirestore.getInstance());
                }
            }
        }
        return instance;
    }

    /**
     * Initializes Zego Call Kit service.
     */
    public void initCallService(@NonNull Application application, @NonNull String userId, @NonNull String userName) {
        ZegoCallHelper.initZegoCallService(application, userId, userName);
    }

    /**
     * Uninitializes Zego Call Kit service.
     */
    public void uninitCallService() {
        ZegoCallHelper.uninitZegoCallService();
    }

    public boolean isCallServiceInitialized() {
        return ZegoCallHelper.isInitialized();
    }

    /**
     * Sets up voice call invitation button.
     */
    public void setupVoiceCallButton(@NonNull ZegoSendCallInvitationButton button, @NonNull String targetUserId, @NonNull String targetUserName) {
        ZegoCallHelper.setupVoiceCallButton(button, targetUserId, targetUserName);
    }

    /**
     * Sets up video call invitation button.
     */
    public void setupVideoCallButton(@NonNull ZegoSendCallInvitationButton button, @NonNull String targetUserId, @NonNull String targetUserName) {
        ZegoCallHelper.setupVideoCallButton(button, targetUserId, targetUserName);
    }

    /**
     * Creates a call room record in Firestore to track call status and logs.
     */
    public void createCallRoom(@NonNull String callerId,
                               @NonNull String callerName,
                               @NonNull String receiverId,
                               @NonNull String receiverName,
                               @NonNull String callType,
                               @NonNull AuthCallback<String> callback) {
        String callRoomId = "call_" + UUID.randomUUID().toString();
        Map<String, Object> room = new HashMap<>();
        room.put("callRoomId", callRoomId);
        room.put("callerId", callerId);
        room.put("callerName", callerName);
        room.put("receiverId", receiverId);
        room.put("receiverName", receiverName);
        room.put("callType", callType);
        room.put("callStatus", STATUS_RINGING);
        room.put("createdAt", Timestamp.now());
        room.put("updatedAt", Timestamp.now());

        firestore.collection(COLLECTION_CALL_ROOMS)
                .document(callRoomId)
                .set(room)
                .addOnSuccessListener(aVoid -> callback.onSuccess(callRoomId))
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Updates call status (RINGING, CONNECTED, ENDED, REJECTED).
     */
    public void updateCallStatus(@NonNull String callRoomId, @NonNull String status, @Nullable AuthCallback<Void> callback) {
        firestore.collection(COLLECTION_CALL_ROOMS)
                .document(callRoomId)
                .update("callStatus", status, "updatedAt", Timestamp.now())
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) callback.onSuccess(null);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onFailure(e.getMessage());
                });
    }

    /**
     * Marks a call room as ENDED and records duration in seconds.
     */
    public void endCall(@NonNull String callRoomId, long durationSeconds, @Nullable AuthCallback<Void> callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("callStatus", STATUS_ENDED);
        updates.put("durationSeconds", Math.max(0L, durationSeconds));
        updates.put("endedAt", Timestamp.now());
        updates.put("updatedAt", Timestamp.now());

        firestore.collection(COLLECTION_CALL_ROOMS)
                .document(callRoomId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) callback.onSuccess(null);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onFailure(e != null ? e.getMessage() : "Failed to end call.");
                });
    }

    /**
     * Listens in real time to callStatus changes on a call_rooms document.
     */
    public ListenerRegistration listenCallStatus(@NonNull String callRoomId, @NonNull AuthCallback<String> callback) {
        return firestore.collection(COLLECTION_CALL_ROOMS)
                .document(callRoomId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    if (snapshot != null && snapshot.exists()) {
                        String status = snapshot.getString("callStatus");
                        if (status != null) {
                            callback.onSuccess(status);
                        }
                    }
                });
    }

    /**
     * Listens in real time for incoming ringing calls targeted at currentUserId.
     */
    public ListenerRegistration listenIncomingCalls(@NonNull String currentUserId,
                                                    @NonNull AuthCallback<IncomingCallInvitation> callback) {
        final Set<String> seenRooms = new HashSet<>();
        return firestore.collection(COLLECTION_CALL_ROOMS)
                .whereEqualTo("receiverId", currentUserId)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    if (value == null) return;
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        String status = doc.getString("callStatus");
                        if (!STATUS_RINGING.equals(status)) continue;
                        String roomId = doc.getString("callRoomId");
                        if (roomId == null || roomId.isEmpty()) roomId = doc.getId();
                        if (!seenRooms.add(roomId)) continue;

                        String callerId = doc.getString("callerId");
                        if (callerId == null || callerId.isEmpty() || callerId.equals(currentUserId)) continue;
                        String callerName = doc.getString("callerName");
                        String callType = doc.getString("callType");
                        callback.onSuccess(new IncomingCallInvitation(
                                roomId,
                                callerId,
                                callerName != null ? callerName : "",
                                callType != null ? callType : CALL_TYPE_VOICE
                        ));
                    }
                });
    }
}

