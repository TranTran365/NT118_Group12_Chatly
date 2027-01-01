package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ContactRepository;

import java.util.ArrayList;
import java.util.List;

public class BlockedPeopleActivity extends AppCompatActivity
        implements UnblockFriendDialogFragment.Listener {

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
    }

    @Override
    protected void onResume() {
        super.onResume();
        load(); // quay về từ profile (vừa unblock) thì tải lại
    }

    private void load() {
        String me = AuthRepository.getInstance().getCurrentUserId();
        if (me == null) return;
        ContactRepository repo = ContactRepository.getInstance();
        repo.getBlocked(me, new AuthCallback<List<Friendship>>() {
            @Override
            public void onSuccess(List<Friendship> list) {
                List<String> ids = new ArrayList<>();
                for (Friendship f : list) ids.add(f.getReceiverId());
                repo.getUsersByIds(ids, new AuthCallback<List<User>>() {
                    @Override
                    public void onSuccess(List<User> users) {
                        items.clear();
                        for (User u : users) {
                            String name = u.getDisplayName() == null ? "?" : u.getDisplayName();
                            items.add(new FriendRequestsAdapter.Item(name, u.getUserId(),
                                    ContactRepository.getCompositeFriendshipId(me, u.getUserId())));
                        }
                        adapter.notifyDataSetChanged();
                        bindState();
                    }

                    @Override
                    public void onFailure(String errorMessage) { toast(errorMessage); }
                });
            }

            @Override
            public void onFailure(String errorMessage) { toast(errorMessage); }
        });
        bindState();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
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
        String me = AuthRepository.getInstance().getCurrentUserId();
        if (me == null || pendingUnblock == null) return;
        ContactRepository.getInstance().unblockUser(me, pendingUnblock.uid, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) { load(); }

            @Override
            public void onFailure(String errorMessage) { toast(errorMessage); }
        });
        pendingUnblock = null;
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