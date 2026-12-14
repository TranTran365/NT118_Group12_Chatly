package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.viewmodel.AuthState;
import com.group12.chatly.viewmodel.ContactViewModel;

import java.util.ArrayList;
import java.util.List;

public class BlockedPeopleActivity extends AppCompatActivity
        implements UnblockFriendDialogFragment.Listener {

    private ContactViewModel contactViewModel;
    private TextView tvSubtitle, tvFooter;
    private RecyclerView rvBlocked;
    private View layoutEmpty;
    private BlockedPeopleAdapter adapter;
    private FriendRequestsAdapter.Item pendingUnblock;
    private final List<FriendRequestsAdapter.Item> items = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_blocked_people);

        contactViewModel = new ViewModelProvider(this).get(ContactViewModel.class);

        tvSubtitle = findViewById(R.id.tvBlockedSubtitle);
        tvFooter = findViewById(R.id.tvBlockedFooter);
        layoutEmpty = findViewById(R.id.layoutBlockedEmpty);
        findViewById(R.id.btnBlockedBack).setOnClickListener(v -> finish());

        rvBlocked = findViewById(R.id.rvBlocked);
        rvBlocked.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BlockedPeopleAdapter(items, new BlockedPeopleAdapter.Listener() {
            @Override
            public void onUnblock(FriendRequestsAdapter.Item item, int position) {
                pendingUnblock = item;
                UnblockFriendDialogFragment.newInstance(item.name)
                        .show(getSupportFragmentManager(), UnblockFriendDialogFragment.TAG);
            }

            @Override
            public void onOpen(FriendRequestsAdapter.Item item) {
                Intent intent = new Intent(BlockedPeopleActivity.this, FriendProfileActivity.class);
                intent.putExtra(FriendProfileActivity.EXTRA_UID, item.uid);
                intent.putExtra(FriendProfileActivity.EXTRA_NAME, item.name);
                intent.putExtra(FriendProfileActivity.EXTRA_BLOCKED, true);
                startActivity(intent);
            }
        });
        rvBlocked.setAdapter(adapter);

        setupInsets();
        observeViewModel();
    }

    @Override
    protected void onStart() {
        super.onStart();
        contactViewModel.startListeningToBlockedUsers();
    }

    @Override
    protected void onStop() {
        super.onStop();
        contactViewModel.stopBlockedListener();
    }

    private void observeViewModel() {
        contactViewModel.getBlockedUsersState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.SUCCESS) {
                items.clear();
                List<User> blockedUsers = state.getData();
                if (blockedUsers != null) {
                    for (User user : blockedUsers) {
                        if (user == null || TextUtils.isEmpty(user.getUserId())) continue;
                        String name = !TextUtils.isEmpty(user.getDisplayName())
                                ? user.getDisplayName()
                                : getString(R.string.chats_unknown_user);
                        items.add(new FriendRequestsAdapter.Item(user.getUserId(), "", name));
                    }
                }
                adapter.notifyDataSetChanged();
                bindState();
            } else if (state.getStatus() == AuthState.Status.ERROR) {
                bindState();
                if (!TextUtils.isEmpty(state.getErrorMessage())) {
                    Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        contactViewModel.getActionState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.ERROR && !TextUtils.isEmpty(state.getErrorMessage())) {
                Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
                contactViewModel.resetActionState();
            } else if (state.getStatus() == AuthState.Status.SUCCESS) {
                contactViewModel.resetActionState();
            }
        });
    }

    /** Cập nhật câu phụ, danh sách, footer và khối rỗng theo số người bị chặn. */
    private void bindState() {
        boolean empty = items.isEmpty();

        tvSubtitle.setText(empty
                ? R.string.blocked_people_subtitle_empty
                : R.string.blocked_people_subtitle);
        rvBlocked.setVisibility(empty ? View.GONE : View.VISIBLE);
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);

        tvFooter.setVisibility(empty ? View.GONE : View.VISIBLE);
        tvFooter.setText(getResources().getQuantityString(
                R.plurals.blocked_people_footer, items.size(), items.size()));
    }

    @Override
    public void onUnblockConfirmed() {
        if (pendingUnblock != null && !TextUtils.isEmpty(pendingUnblock.uid)) {
            String targetUid = pendingUnblock.uid;
            pendingUnblock = null;
            contactViewModel.unblockUser(targetUid);
        }
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootBlockedPeople);
        View header = findViewById(R.id.layoutBlockedHeader);
        View content = findViewById(R.id.layoutBlockedContent);
        final int headerTop = header.getPaddingTop();
        final int contentBottom = content.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            header.setPadding(header.getPaddingLeft(), headerTop + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                    content.getPaddingRight(), contentBottom + bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}