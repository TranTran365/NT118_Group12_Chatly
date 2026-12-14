package com.group12.chatly.ui.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.List;

public class BlockedPeopleAdapter extends RecyclerView.Adapter<BlockedPeopleAdapter.VH> {

    public interface Listener {
        void onUnblock(FriendRequestsAdapter.Item item, int position);
        void onOpen(FriendRequestsAdapter.Item item);
    }

    private final List<FriendRequestsAdapter.Item> items;
    private final Listener listener;

    public BlockedPeopleAdapter(List<FriendRequestsAdapter.Item> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_blocked_person, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        FriendRequestsAdapter.Item item = items.get(position);
        h.tvInitials.setText(FriendRequestsAdapter.initialsOf(item.name));
        h.tvName.setText(item.name);
        h.btnUnblock.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) listener.onUnblock(items.get(pos), pos);
        });

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onOpen(item);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvInitials, tvName, btnUnblock;
        VH(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvBlockedInitials);
            tvName = itemView.findViewById(R.id.tvBlockedName);
            btnUnblock = itemView.findViewById(R.id.btnUnblock);
        }
    }
}