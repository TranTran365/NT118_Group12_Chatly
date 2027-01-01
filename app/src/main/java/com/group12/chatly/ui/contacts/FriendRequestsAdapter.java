package com.group12.chatly.ui.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.List;
import java.util.Locale;

public class FriendRequestsAdapter extends RecyclerView.Adapter<FriendRequestsAdapter.VH> {

    /** Dữ liệu hiển thị của 1 lời mời (tạm cho UI; thay bằng Friendship/User ở bước logic). */
    public static class Item {
        public final String name;
        public final String uid;
        public final String friendshipId;

        public Item(String name) { this(name, null, null); }

        public Item(String name, String uid, String friendshipId) {
            this.name = name;
            this.uid = uid;
            this.friendshipId = friendshipId;
        }
    }

    public interface Listener {
        void onAccept(Item item, int position);
        void onDecline(Item item, int position);
    }

    private final List<Item> items;
    private final Listener listener;

    public FriendRequestsAdapter(List<Item> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_friend_request, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = items.get(position);
        h.tvInitials.setText(initialsOf(item.name));
        h.tvName.setText(item.name);
        h.btnAccept.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) listener.onAccept(items.get(pos), pos);
        });
        h.btnDecline.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) listener.onDecline(items.get(pos), pos);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static String initialsOf(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.getDefault());
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvInitials, tvName, btnAccept, btnDecline;
        VH(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvRequestInitials);
            tvName = itemView.findViewById(R.id.tvRequestName);
            btnAccept = itemView.findViewById(R.id.btnRequestAccept);
            btnDecline = itemView.findViewById(R.id.btnRequestDecline);
        }
    }
}