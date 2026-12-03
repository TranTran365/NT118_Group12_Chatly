package com.group12.chatly.ui.contacts;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.group12.chatly.R;

public class FriendProfileActivity extends AppCompatActivity
        implements BlockFriendDialogFragment.Listener, RemoveFriendDialogFragment.Listener {

    // Khóa dữ liệu truyền vào (bước logic sẽ đổi sang truyền uid rồi tự load)
    public static final String EXTRA_NAME = "extra_name";
    public static final String EXTRA_BIO = "extra_bio";
    public static final String EXTRA_ONLINE = "extra_online";
    public static final String EXTRA_SINCE = "extra_since";

    private String friendName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_profile);

        findViewById(R.id.btnFriendProfileBack).setOnClickListener(v -> finish());

        // Giá trị mẫu để so với Figma khi chạy trực tiếp (không có extras)
        String name = orDefault(getIntent().getStringExtra(EXTRA_NAME), "Minh Anh");
        friendName = name;
        String bio = orDefault(getIntent().getStringExtra(EXTRA_BIO), "coffee walks & little adventures ☕");
        String since = orDefault(getIntent().getStringExtra(EXTRA_SINCE), "october 2026");
        boolean online = getIntent().getBooleanExtra(EXTRA_ONLINE, true);

        ((TextView) findViewById(R.id.tvFriendInitials)).setText(FriendRequestsAdapter.initialsOf(name));
        ((TextView) findViewById(R.id.tvFriendName)).setText(name);
        ((TextView) findViewById(R.id.tvFriendBio)).setText(bio);
        ((TextView) findViewById(R.id.tvFriendSince)).setText(getString(R.string.friend_profile_since, since));
        ((TextView) findViewById(R.id.tvFriendStatus)).setText(
                online ? R.string.friend_profile_online : R.string.friend_profile_offline);
        findViewById(R.id.vFriendOnlineDot).setVisibility(online ? View.VISIBLE : View.GONE);

        // TODO (bước logic): message -> ChatActivity, voice/video -> ZegoCallHelper,
        // block -> blockUser() (chưa có), remove -> ContactViewModel.removeContact(...)
        findViewById(R.id.btnFriendMessage).setOnClickListener(v -> { });
        findViewById(R.id.btnFriendVoice).setOnClickListener(v -> { });
        findViewById(R.id.btnFriendVideo).setOnClickListener(v -> { });
        findViewById(R.id.btnFriendBlock).setOnClickListener(v ->
                BlockFriendDialogFragment.newInstance(friendName)
                        .show(getSupportFragmentManager(), BlockFriendDialogFragment.TAG));
        findViewById(R.id.btnFriendRemove).setOnClickListener(v ->
                RemoveFriendDialogFragment.newInstance(friendName)
                        .show(getSupportFragmentManager(), RemoveFriendDialogFragment.TAG));

        setupInsets();
    }

    @Override
    public void onBlockConfirmed() {
        // TODO (bước logic): gọi blockUser() khi Backend thêm, rồi finish()
    }

    @Override
    public void onRemoveConfirmed() {
        // TODO (bước logic): gọi ContactViewModel.removeContact(...) rồi finish()
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootFriendProfile);
        View header = findViewById(R.id.layoutFriendProfileHeader);
        View content = findViewById(R.id.layoutFriendProfileContent);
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