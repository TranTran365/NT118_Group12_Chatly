package com.group12.chatly.ui.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.List;

public class LockedChatsAdapter extends RecyclerView.Adapter<LockedChatsAdapter.VH> {

    public static class Item {
        public final String chatId, name, subtitle, otherUserId;
        public final boolean isGroup;

        public Item(String chatId, String name, String subtitle, boolean isGroup, String otherUserId) {
            this.chatId = chatId;
            this.name = name;
            this.subtitle = subtitle;
            this.isGroup = isGroup;
            this.otherUserId = otherUserId;
        }
    }

    public interface Listener {
        void onUnlock(Item item);
        void onOpen(Item item);
    }

    private final List<Item> items;
    private final Listener listener;

    public LockedChatsAdapter(List<Item> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_locked_chat, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = items.get(position);
        h.tvInitials.setText(FriendRequestsAdapter.initialsOf(item.name));
        h.tvName.setText(item.name);
        h.tvSub.setText(item.subtitle);
        h.itemView.setOnClickListener(v -> listener.onOpen(item));
        h.btnUnlock.setOnClickListener(v -> listener.onUnlock(item));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvInitials, tvName, tvSub;
        final View btnUnlock;

        VH(@NonNull View v) {
            super(v);
            tvInitials = v.findViewById(R.id.tvLockedInitials);
            tvName = v.findViewById(R.id.tvLockedName);
            tvSub = v.findViewById(R.id.tvLockedSub);
            btnUnlock = v.findViewById(R.id.btnUnlockChat);
        }
    }
}
