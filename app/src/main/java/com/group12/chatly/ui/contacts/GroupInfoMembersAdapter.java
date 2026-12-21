package com.group12.chatly.ui.contacts;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class GroupInfoMembersAdapter extends RecyclerView.Adapter<GroupInfoMembersAdapter.VH> {

    public static class Item {
        public final String uid, name, status;
        public final boolean online, admin;

        public Item(String uid, String name, String status, boolean online, boolean admin) {
            this.uid = uid;
            this.name = name;
            this.status = status;
            this.online = online;
            this.admin = admin;
        }
    }

    public interface Listener {
        void onSelectionChanged(Set<String> selectedUids);
    }

    private final List<Item> items;
    private final boolean viewerIsAdmin; // chỉ admin mới thấy vòng tròn chọn (trên member thường)
    private final Listener listener;
    private final Set<String> selected = new HashSet<>();

    public GroupInfoMembersAdapter(List<Item> items, boolean viewerIsAdmin, Listener listener) {
        this.items = items;
        this.viewerIsAdmin = viewerIsAdmin;
        this.listener = listener;
    }

    public Set<String> getSelectedUids() { return new HashSet<>(selected); }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_group_info_member, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = items.get(position);
        h.tvInitials.setText(FriendRequestsAdapter.initialsOf(item.name));
        h.tvName.setText(item.name);
        h.tvStatus.setText(item.status);
        h.vOnlineDot.setVisibility(item.online ? View.VISIBLE : View.GONE);
        h.tvAdminBadge.setVisibility(item.admin ? View.VISIBLE : View.GONE);

        boolean selectable = viewerIsAdmin && !item.admin;
        h.vSelect.setVisibility(selectable ? View.VISIBLE : View.GONE);
        h.vSelect.setSelected(selected.contains(item.uid));
        h.itemView.setClickable(selectable);
        h.itemView.setOnClickListener(selectable ? v -> {
            if (!selected.remove(item.uid)) selected.add(item.uid);
            notifyItemChanged(h.getBindingAdapterPosition());
            if (listener != null) listener.onSelectionChanged(getSelectedUids());
        } : null);
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvInitials, tvName, tvStatus, tvAdminBadge;
        final View vOnlineDot, vSelect;

        VH(@NonNull View v) {
            super(v);
            tvInitials = v.findViewById(R.id.tvMemberInitials);
            tvName = v.findViewById(R.id.tvMemberName);
            tvStatus = v.findViewById(R.id.tvMemberStatus);
            tvAdminBadge = v.findViewById(R.id.tvMemberAdminBadge);
            vOnlineDot = v.findViewById(R.id.vMemberOnlineDot);
            vSelect = v.findViewById(R.id.vMemberSelect);
        }
    }
}