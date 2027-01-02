package com.group12.chatly.multimedia.call;

import android.app.Application;
import android.app.Activity;
import android.text.TextUtils;
import android.util.Log;

import com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallService;
import com.zegocloud.uikit.prebuilt.call.invite.ZegoUIKitPrebuiltCallInvitationConfig;
import com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton;
import com.zegocloud.uikit.service.defines.ZegoUIKitUser;
import com.zegocloud.uikit.plugin.invitation.ZegoInvitationType;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Helper class for initializing and managing ZegoCloud Audio and Video Call Kit.
 */
public final class ZegoCallHelper {

    private static final String TAG = "ZegoCallHelper";
    private static volatile boolean isInitialized = false;
    private static final AtomicLong initializationVersion = new AtomicLong();
    private static String initializedUserId;

    private ZegoCallHelper() {
    }

    /**
     * Initializes ZegoUIKitPrebuiltCallService for the logged-in user.
     */
    public static void initZegoCallService(Application application, String userId, String userName) {
        if (application == null || userId == null || userName == null || !ZegoConfig.isConfigured()) {
            Log.w(TAG, "Cannot init ZegoCallService: invalid arguments");
            return;
        }

        try {
            if (isInitialized && userId.equals(initializedUserId)) return;
            if (isInitialized) uninitZegoCallService();
            ZegoUIKitPrebuiltCallInvitationConfig callInvitationConfig = new ZegoUIKitPrebuiltCallInvitationConfig();
            ZegoUIKitPrebuiltCallService.init(application, ZegoConfig.getAppId(), ZegoConfig.getAppSign(), userId, userName, callInvitationConfig);
            isInitialized = true;
            initializedUserId = userId;
            initializationVersion.incrementAndGet();
            Log.i(TAG, "ZegoCallService initialized successfully for user: " + userId);
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize ZegoCallService: " + e.getMessage(), e);
        }
    }

    /** A short-lived user-specific token is supplied at runtime; no token is stored in the APK. */
    public static boolean initWithToken(Application application, long appId, String token,
                                        String userId, String userName) {
        if (application == null || appId <= 0 || TextUtils.isEmpty(token) || TextUtils.isEmpty(userId)
                || !userId.matches("[A-Za-z0-9_]+") || TextUtils.isEmpty(userName)) return false;
        try {
            if (isInitialized) uninitZegoCallService();
            ZegoUIKitPrebuiltCallService.initWithToken(application, appId, token, userId, userName,
                    new ZegoUIKitPrebuiltCallInvitationConfig());
            initializedUserId = userId;
            isInitialized = true;
            initializationVersion.incrementAndGet();
            return true;
        } catch (RuntimeException e) {
            Log.e(TAG, "Could not initialize call service");
            return false;
        }
    }

    public interface CallErrorListener {
        void onError();
    }

    public static boolean startCall(Activity activity, String targetUserId, String targetUserName,
                                    boolean video, CallErrorListener errorListener) {
        if (!isInitialized || activity == null || TextUtils.isEmpty(targetUserId)
                || !targetUserId.matches("[A-Za-z0-9_]+")) return false;
        String name = TextUtils.isEmpty(targetUserName) ? "Chatly user" : targetUserName;
        List<ZegoUIKitUser> invitees = Collections.singletonList(new ZegoUIKitUser(targetUserId, name));
        try {
            ZegoUIKitPrebuiltCallService.sendInvitationWithUIChange(activity, invitees,
                    video ? ZegoInvitationType.VIDEO_CALL : ZegoInvitationType.VOICE_CALL,
                    (Map<String, Object> result) -> {
                        Object code = result == null ? null : result.get("code");
                        Object failed = result == null ? null : result.get("errorInvitees");
                        if (!(code instanceof Number) || ((Number) code).intValue() != 0
                                || (failed instanceof List && !((List<?>) failed).isEmpty())) {
                            if (errorListener != null) activity.runOnUiThread(errorListener::onError);
                        }
                    });
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not start call", e);
            return false;
        }
    }

    /**
     * De-initializes ZegoUIKitPrebuiltCallService on user logout.
     */
    public static void uninitZegoCallService() {
        try {
            if (isInitialized) {
                ZegoUIKitPrebuiltCallService.unInit();
                Log.i(TAG, "ZegoCallService uninitialized.");
            }
        } catch (Exception e) {
            Log.w(TAG, "Error uninitializing ZegoCallService: " + e.getMessage());
        } finally {
            isInitialized = false;
            initializedUserId = null;
            initializationVersion.incrementAndGet();
        }
    }

    /**
     * Configures a ZegoSendCallInvitationButton for 1-1 Audio Call.
     */
    public static void setupVoiceCallButton(ZegoSendCallInvitationButton button, String targetUserId, String targetUserName) {
        if (button == null) return;
        button.setIsVideoCall(false);
        button.setInvitees(Collections.singletonList(new ZegoUIKitUser(targetUserId, targetUserName)));
    }

    /**
     * Configures a ZegoSendCallInvitationButton for 1-1 Video Call.
     */
    public static void setupVideoCallButton(ZegoSendCallInvitationButton button, String targetUserId, String targetUserName) {
        if (button == null) return;
        button.setIsVideoCall(true);
        button.setInvitees(Collections.singletonList(new ZegoUIKitUser(targetUserId, targetUserName)));
    }

    public static boolean isInitialized() {
        return isInitialized;
    }

    /** Changes whenever a manual or automatic configuration is replaced. */
    public static long getInitializationVersion() {
        return initializationVersion.get();
    }
}

