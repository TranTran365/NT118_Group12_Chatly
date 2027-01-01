package com.group12.chatly.utils;

import android.content.Context;
import android.content.SharedPreferences;

/** Tắt thông báo theo từng chat (lưu trên máy). */
public final class ChatMuteManager {

    private ChatMuteManager() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("chatly_chat_mute", Context.MODE_PRIVATE);
    }

    public static boolean isMuted(Context c, String uid, String chatId) {
        return uid != null && chatId != null && prefs(c).getBoolean(uid + "/" + chatId, false);
    }

    public static void setMuted(Context c, String uid, String chatId, boolean muted) {
        if (uid == null || chatId == null) return;
        prefs(c).edit().putBoolean(uid + "/" + chatId, muted).apply();
    }
}
