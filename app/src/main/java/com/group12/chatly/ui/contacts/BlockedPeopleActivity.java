package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.ArrayList;
import java.util.List;

public class BlockedPeopleActivity extends AppCompatActivity
        implements UnblockFriendDialogFragment.Listener {

    // TODO: bỏ khi làm logic. true = xem frame blocked_list_empty, false = có 1 người (Quân Lê).
    private static final boolean PREVIEW_EMPTY = true;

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
                intent.putExtra(FriendProfileActivity.EXTRA_NAME, item.name);
                intent.putExtra(FriendProfileActivity.EXTRA_BLOCKED, true);
                startActivity(intent);
            }
        });
        rvBlocked.setAdapter(adapter);

        setupInsets();
        showPreview();
    }

    /** Dữ liệu mẫu để so với Figma. Thay bằng dữ liệu thật ở bước logic. */
    private void showPreview() {
        items.clear();
        if (!PREVIEW_EMPTY) items.add(new FriendRequestsAdapter.Item("Quân Lê"));
        adapter.notifyDataSetChanged();
        bindState();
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
        // TODO (bước logic): gọi unblock thật cho pendingUnblock.
        // Hiện chỉ bỏ khỏi danh sách mẫu để xem được frame rỗng.
        if (pendingUnblock != null) {
            items.remove(pendingUnblock);
            pendingUnblock = null;
            adapter.notifyDataSetChanged();
            bindState();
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