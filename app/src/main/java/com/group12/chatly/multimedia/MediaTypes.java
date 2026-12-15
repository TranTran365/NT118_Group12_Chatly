package com.group12.chatly.multimedia;

import com.group12.chatly.data.model.Message;

import java.util.Locale;

/** Small, platform-independent rules used when selecting and naming attachments. */
public final class MediaTypes {
    private MediaTypes() { }

    public static String typeForMime(String mimeType) {
        if (mimeType == null) return null;
        String normalized = mimeType.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("image/")) return Message.TYPE_IMAGE;
        if (normalized.startsWith("video/")) return Message.TYPE_VIDEO;
        return null;
    }

    public static String safeFileName(String name) {
        if (name == null) return "attachment";
        StringBuilder safe = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            safe.append(ch == '/' || ch == '\\' || Character.isISOControl(ch) ? '_' : ch);
        }
        String result = safe.toString().trim();
        return result.isEmpty() ? "attachment" : result;
    }
}
