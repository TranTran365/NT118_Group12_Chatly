package com.group12.chatly.ui.chat;

import android.content.Context;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.group12.chatly.R;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NewChatPickerAdapter extends RecyclerView.Adapter<NewChatPickerAdapter.VH> {

    public static class Item {
        public final String uid;
        public final String name;
        public final String avatarUrl;
        public final boolean online;
        public final long lastSeenMillis; // 0 = không rõ

        public Item(String uid, String name, String avatarUrl, boolean online, long lastSeenMillis) {
            this.uid = uid;
            this.name = name;
            this.avatarUrl = avatarUrl;
            this.online = online;
            this.lastSeenMillis = lastSeenMillis;
        }
    }

    public interface Listener {
        void onPick(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final Listener listener;

    public NewChatPickerAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Item> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_new_chat_person, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = items.get(position);
        Context ctx = h.itemView.getContext();

        char letter = letterOf(item.name);
        boolean showLetter = position == 0 || letter != letterOf(items.get(position - 1).name);
        h.tvLetter.setVisibility(showLetter ? View.VISIBLE : View.GONE);
        h.tvLetter.setText(String.valueOf(letter));

        h.tvName.setText(item.name);

        // Avatar: có ảnh thì Glide, không thì chữ cái đầu
        if (!TextUtils.isEmpty(item.avatarUrl)) {
            h.tvInitials.setVisibility(View.GONE);
            h.ivAvatar.setVisibility(View.VISIBLE);
            Glide.with(h.ivAvatar).load(item.avatarUrl).circleCrop().into(h.ivAvatar);
        } else {
            Glide.with(h.ivAvatar).clear(h.ivAvatar);
            h.ivAvatar.setVisibility(View.GONE);
            h.tvInitials.setVisibility(View.VISIBLE);
            h.tvInitials.setText(initialsOf(item.name));
        }

        // Online: viền vàng + chấm vàng
        h.avatar.setBackgroundResource(item.online
                ? R.drawable.bg_contacts_avatar : R.drawable.bg_add_friend_avatar);
        h.vOnlineDot.setVisibility(item.online ? View.VISIBLE : View.GONE);

        // Trạng thái: online = xanh, còn lại = muted
        h.tvStatus.setTextAppearance(R.style.TextAppearance_Chatly_Register_Muted);
        h.tvStatus.setTextSize(12);
        if (item.online) {
            h.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.chatly_blue));
        }
        h.tvStatus.setText(statusOf(ctx, item));

        h.row.setOnClickListener(v -> {
            if (listener != null) listener.onPick(item);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    private static String statusOf(Context ctx, Item item) {
        if (item.online) return ctx.getString(R.string.new_chat_status_online);
        if (item.lastSeenMillis <= 0) return ctx.getString(R.string.new_chat_status_offline);
        CharSequence rel = DateUtils.getRelativeTimeSpanString(
                item.lastSeenMillis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS);
        return ctx.getString(R.string.new_chat_last_seen, rel);
    }

    /** Chữ cái nhóm: bỏ dấu tiếng Việt để "Ân", "Đức" rơi đúng vào A, D. */
    static char letterOf(String name) {
        if (name == null || name.trim().isEmpty()) return '#';
        String s = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D');
        if (s.isEmpty()) return '#';
        char c = Character.toUpperCase(s.charAt(0));
        return Character.isLetter(c) ? c : '#';
    }

    private static String initialsOf(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.getDefault());
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvLetter, tvInitials, tvName, tvStatus;
        final View row, avatar, vOnlineDot;
        final ImageView ivAvatar;

        VH(@NonNull View itemView) {
            super(itemView);
            tvLetter = itemView.findViewById(R.id.tvPickLetter);
            tvInitials = itemView.findViewById(R.id.tvPickInitials);
            tvName = itemView.findViewById(R.id.tvPickName);
            tvStatus = itemView.findViewById(R.id.tvPickStatus);
            row = itemView.findViewById(R.id.layoutPickRow);
            avatar = itemView.findViewById(R.id.flPickAvatar);
            vOnlineDot = itemView.findViewById(R.id.vPickOnlineDot);
            ivAvatar = itemView.findViewById(R.id.ivPickAvatar);
        }
    }
}