package com.group12.chatly.ui.contacts;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.group12.chatly.R;

public class FriendProfileActivity extends AppCompatActivity
        implements BlockFriendDialogFragment.Listener,
        RemoveFriendDialogFragment.Listener,
        UnblockFriendDialogFragment.Listener {

    // Khóa dữ liệu truyền vào (bước logic sẽ đổi sang truyền uid rồi tự load)
    public static final String EXTRA_NAME = "extra_name";
    public static final String EXTRA_BIO = "extra_bio";
    public static final String EXTRA_ONLINE = "extra_online";
    public static final String EXTRA_SINCE = "extra_since";
    public static final String EXTRA_BLOCKED = "extra_blocked";

    // TODO: bỏ khi làm logic. true = xem frame friend_profile_blocked khi chạy trực tiếp.
    private static final boolean PREVIEW_BLOCKED = false;

    private String friendName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_profile);

        findViewById(R.id.btnFriendProfileBack).setOnClickListener(v -> finish());

        boolean blocked = getIntent().getBooleanExtra(EXTRA_BLOCKED, PREVIEW_BLOCKED);

        // Giá trị mẫu để so với Figma khi chạy trực tiếp (không có extras)
        String name = orDefault(getIntent().getStringExtra(EXTRA_NAME), blocked ? "Quân Lê" : "Minh Anh");
        String bio = orDefault(getIntent().getStringExtra(EXTRA_BIO),
                blocked ? "taking life one day at a time." : "coffee walks & little adventures ☕");
        String since = orDefault(getIntent().getStringExtra(EXTRA_SINCE), "october 2026");
        boolean online = getIntent().getBooleanExtra(EXTRA_ONLINE, true);
        friendName = name;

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
        findViewById(R.id.btnFriendUnblock).setOnClickListener(v ->
                UnblockFriendDialogFragment.newInstance(friendName)
                        .show(getSupportFragmentManager(), UnblockFriendDialogFragment.TAG));

        if (blocked) applyBlockedState(since);

        setupInsets();
    }

    /** Frame friend_profile_blocked: avatar trơn, nút mờ, thay block/remove bằng unblock. */
    private void applyBlockedState(String since) {
        int muted = ContextCompat.getColor(this, R.color.friend_blocked_muted);

        ((TextView) findViewById(R.id.tvFriendTagline)).setText(R.string.blocked_people_tagline);
        findViewById(R.id.tvFriendInitials).setBackgroundResource(R.drawable.bg_add_friend_avatar);
        findViewById(R.id.vFriendOnlineDot).setVisibility(View.GONE);

        TextView status = findViewById(R.id.tvFriendStatus);
        status.setText(R.string.friend_profile_blocked_status);
        status.setTextColor(muted);

        ((TextView) findViewById(R.id.tvFriendSince)).setText(R.string.friend_profile_blocked_about);

        // 3 nút message / voice / video: nền xám, icon + chữ xám, không bấm được
        int[] cardIds = {R.id.btnFriendMessage, R.id.btnFriendVoice, R.id.btnFriendVideo};
        for (int id : cardIds) {
            ViewGroup card = findViewById(id);
            card.setBackgroundResource(R.drawable.bg_friend_action_disabled);
            card.setClickable(false);
            card.setEnabled(false);
            for (int i = 0; i < card.getChildCount(); i++) {
                View child = card.getChildAt(i);
                if (child instanceof ImageView) {
                    ((ImageView) child).setImageTintList(ColorStateList.valueOf(muted));
                } else if (child instanceof TextView) {
                    ((TextView) child).setTextColor(muted);
                }
            }
        }

        findViewById(R.id.layoutFriendActions).setVisibility(View.GONE);
        findViewById(R.id.btnFriendUnblock).setVisibility(View.VISIBLE);
        findViewById(R.id.tvFriendBlockedFooter).setVisibility(View.VISIBLE);
    }

    @Override
    public void onBlockConfirmed() {
        // TODO (bước logic): gọi blockUser() khi Backend thêm, rồi finish()
    }

    @Override
    public void onRemoveConfirmed() {
        // TODO (bước logic): gọi ContactViewModel.removeContact(...) rồi finish()
    }

    @Override
    public void onUnblockConfirmed() {
        // TODO (bước logic): gọi unblock rồi load lại màn ở trạng thái bình thường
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