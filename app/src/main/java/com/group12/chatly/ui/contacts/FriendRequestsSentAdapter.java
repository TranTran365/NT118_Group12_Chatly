package com.group12.chatly.ui.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.List;

public class FriendRequestsSentAdapter extends RecyclerView.Adapter<FriendRequestsSentAdapter.VH> {

    public interface Listener {
        void onCancel(FriendRequestsAdapter.Item item, int position);
    }

    private final List<FriendRequestsAdapter.Item> items;
    private final Listener listener;

    public FriendRequestsSentAdapter(List<FriendRequestsAdapter.Item> items, Listener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_friend_request_sent, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        FriendRequestsAdapter.Item item = items.get(position);
        h.tvInitials.setText(FriendRequestsAdapter.initialsOf(item.name));
        h.tvName.setText(item.name);
        h.btnCancel.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) listener.onCancel(items.get(pos), pos);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    public static class VH extends RecyclerView.ViewHolder {
        final TextView tvInitials, tvName, btnCancel;
        VH(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvSentInitials);
            tvName = itemView.findViewById(R.id.tvSentName);
            btnCancel = itemView.findViewById(R.id.btnSentCancel);
        }
    }
}
