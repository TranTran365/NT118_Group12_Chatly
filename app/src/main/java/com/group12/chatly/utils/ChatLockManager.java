package com.group12.chatly.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class ChatLockManager {
    private static final String PREFS = "chatly_chat_lock";

    private ChatLockManager() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static Set<String> read(Context c, String uid) {
        // phải copy: StringSet từ SharedPreferences không được sửa trực tiếp
        return new HashSet<>(prefs(c).getStringSet("locked_" + uid, Collections.emptySet()));
    }

    public static Set<String> getAll(Context c, String uid) {
        return uid == null ? new HashSet<>() : read(c, uid);
    }

    public static boolean isLocked(Context c, String uid, String chatId) {
        return uid != null && chatId != null && read(c, uid).contains(chatId);
    }

    public static void setLocked(Context c, String uid, String chatId, boolean locked) {
        if (uid == null || chatId == null) return;
        Set<String> s = read(c, uid);
        if (locked) s.add(chatId); else s.remove(chatId);
        prefs(c).edit().putStringSet("locked_" + uid, s).apply();
    }

    public static int count(Context c, String uid) {
        return uid == null ? 0 : read(c, uid).size();
    }

    /** Gọi khi PIN bị xoá (quên PIN...). */
    public static void clearAll(Context c) {
        prefs(c).edit().clear().apply();
    }
}