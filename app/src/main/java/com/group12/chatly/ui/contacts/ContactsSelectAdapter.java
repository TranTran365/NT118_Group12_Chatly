package com.group12.chatly.ui.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.ArrayList;
import java.util.List;

public class ContactsSelectAdapter extends RecyclerView.Adapter<ContactsSelectAdapter.VH> {

    /** Dữ liệu hiển thị của thành viên được chọn. */
    public static class Item {
        public final String uid;
        public final String name;
        public final String status;
        public final boolean online;
        public boolean selected;

        public Item(String name, String status, boolean online) {
            this("", name, status, online);
        }

        public Item(String uid, String name, String status, boolean online) {
            this.uid = uid;
            this.name = name;
            this.status = status;
            this.online = online;
        }
    }

    public interface Listener {
        void onToggle(Item item);
    }

    private final List<Item> shown = new ArrayList<>();
    private final Listener listener;

    public ContactsSelectAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Item> items) {
        shown.clear();
        shown.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_contact_select, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = shown.get(position);
        char letter = (item.name != null && !item.name.isEmpty()) ? Character.toUpperCase(item.name.charAt(0)) : '#';
        String prevName = position > 0 ? shown.get(position - 1).name : "";
        char prevLetter = (prevName != null && !prevName.isEmpty()) ? Character.toUpperCase(prevName.charAt(0)) : '#';
        boolean showLetter = position == 0 || letter != prevLetter;
        h.tvLetter.setVisibility(showLetter ? View.VISIBLE : View.GONE);
        h.tvLetter.setText(String.valueOf(letter));

        h.tvInitials.setText(FriendRequestsAdapter.initialsOf(item.name));
        h.tvName.setText(item.name);
        h.vOnlineDot.setVisibility(item.online ? View.VISIBLE : View.GONE);

        // Trạng thái: online = xanh, còn lại = muted
        h.tvStatus.setTextAppearance(R.style.TextAppearance_Chatly_Register_Muted);
        h.tvStatus.setTextSize(12);
        if (item.online) {
            h.tvStatus.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.chatly_blue));
        }
        h.tvStatus.setText(item.status);


        h.row.setBackgroundResource(item.selected
                ? R.drawable.bg_select_row_selected : android.R.color.transparent);
        h.avatar.setBackgroundResource(item.selected
                ? R.drawable.bg_contacts_avatar : R.drawable.bg_add_friend_avatar);
        h.ivCheck.setSelected(item.selected);
        h.ivCheck.setImageResource(item.selected ? R.drawable.ic_select_check : 0);

        h.row.setOnClickListener(v -> {
            if (listener != null) listener.onToggle(item);
        });
    }

    @Override
    public int getItemCount() { return shown.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvLetter, tvInitials, tvName, tvStatus;
        final View row, avatar, vOnlineDot;
        final ImageView ivCheck;

        VH(@NonNull View itemView) {
            super(itemView);
            tvLetter = itemView.findViewById(R.id.tvSelectLetter);
            tvInitials = itemView.findViewById(R.id.tvSelectInitials);
            tvName = itemView.findViewById(R.id.tvSelectName);
            tvStatus = itemView.findViewById(R.id.tvSelectStatus);
            row = itemView.findViewById(R.id.layoutSelectRow);
            avatar = itemView.findViewById(R.id.flSelectAvatar);
            vOnlineDot = itemView.findViewById(R.id.vSelectOnlineDot);
            ivCheck = itemView.findViewById(R.id.ivSelectCheck);
        }
    }
}