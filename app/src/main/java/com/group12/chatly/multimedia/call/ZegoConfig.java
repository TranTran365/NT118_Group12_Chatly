package com.group12.chatly.multimedia.call;

import com.group12.chatly.BuildConfig;

/**
 * ZEGOCLOUD configuration parameters.
 * Reads defaults from BuildConfig (configured via local.properties) with safe runtime fallbacks.
 */
public final class ZegoConfig {

    public static final long DEFAULT_APP_ID = BuildConfig.ZEGO_APP_ID;
    public static final String DEFAULT_APP_SIGN = BuildConfig.ZEGO_APP_SIGN;

    private static long currentAppId = DEFAULT_APP_ID;
    private static String currentAppSign = DEFAULT_APP_SIGN;

    private ZegoConfig() {
    }

    public static synchronized void setCredentials(long appId, String appSign) {
        if (appId > 0 && appSign != null && !appSign.trim().isEmpty()) {
            currentAppId = appId;
            currentAppSign = appSign.trim();
        }
    }

    public static synchronized long getAppId() {
        return currentAppId;
    }

    public static synchronized String getAppSign() {
        return currentAppSign;
    }

    public static synchronized boolean isConfigured() {
        return currentAppId > 0
                && currentAppId != 1234567890L
                && currentAppSign != null
                && !currentAppSign.equals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
                && currentAppSign.matches("[0-9a-fA-F]{64}");
    }

    public static synchronized void resetToDefault() {
        currentAppId = DEFAULT_APP_ID;
        currentAppSign = DEFAULT_APP_SIGN;
    }
}
