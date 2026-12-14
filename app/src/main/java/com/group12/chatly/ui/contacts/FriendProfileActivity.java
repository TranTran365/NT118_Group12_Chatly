package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.data.repository.ContactRepository;
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.ui.chat.ChatActivity;
import com.group12.chatly.viewmodel.AuthState;
import com.group12.chatly.viewmodel.ContactViewModel;
import com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton;

public class FriendProfileActivity extends AppCompatActivity
        implements BlockFriendDialogFragment.Listener,
        RemoveFriendDialogFragment.Listener,
        UnblockFriendDialogFragment.Listener {

    public static final String EXTRA_UID = "extra_uid";
    public static final String EXTRA_NAME = "extra_name";
    public static final String EXTRA_BIO = "extra_bio";
    public static final String EXTRA_ONLINE = "extra_online";
    public static final String EXTRA_SINCE = "extra_since";
    public static final String EXTRA_BLOCKED = "extra_blocked";

    // Chỉ dùng khi chạy thẳng màn này (không có extras): true = xem frame friend_profile_blocked.
    private static final boolean PREVIEW_BLOCKED = false;

    private ContactViewModel contactViewModel;
    private String friendUid;
    private String friendName;
    private boolean pendingFinishOnAction = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_profile);

        contactViewModel = new ViewModelProvider(this).get(ContactViewModel.class);
        findViewById(R.id.btnFriendProfileBack).setOnClickListener(v -> finish());

        Intent in = getIntent();
        boolean preview = !in.hasExtra(EXTRA_NAME);
        boolean blocked = preview ? PREVIEW_BLOCKED : in.getBooleanExtra(EXTRA_BLOCKED, false);

        friendUid = in.getStringExtra(EXTRA_UID);
        String name = preview ? (blocked ? "Quân Lê" : "Minh Anh") : nz(in.getStringExtra(EXTRA_NAME));
        String bio = preview ? (blocked ? "taking life one day at a time."
                                : "coffee walks & little adventures ☕") : nz(in.getStringExtra(EXTRA_BIO));
        String since = preview ? "october 2026" : nz(in.getStringExtra(EXTRA_SINCE));
        boolean online = preview ? !blocked : in.getBooleanExtra(EXTRA_ONLINE, false);
        friendName = name;

        ((TextView) findViewById(R.id.tvFriendInitials)).setText(FriendRequestsAdapter.initialsOf(name));
        ((TextView) findViewById(R.id.tvFriendName)).setText(name);

        TextView tvBio = findViewById(R.id.tvFriendBio);
        tvBio.setText(bio);
        tvBio.setVisibility(bio.isEmpty() ? View.GONE : View.VISIBLE);

        boolean hasSince = !since.isEmpty();
        TextView tvSince = findViewById(R.id.tvFriendSince);
        tvSince.setText(getString(R.string.friend_profile_since, since));
        tvSince.setVisibility(hasSince ? View.VISIBLE : View.GONE);
        findViewById(R.id.tvFriendAboutLabel).setVisibility(hasSince ? View.VISIBLE : View.GONE);

        ((TextView) findViewById(R.id.tvFriendStatus)).setText(
                online ? R.string.friend_profile_online : R.string.friend_profile_offline);
        findViewById(R.id.vFriendOnlineDot).setVisibility(online ? View.VISIBLE : View.GONE);

        findViewById(R.id.btnFriendMessage).setOnClickListener(v -> openChat());
        findViewById(R.id.btnFriendVoice).setOnClickListener(v -> startCall(false));
        findViewById(R.id.btnFriendVideo).setOnClickListener(v -> startCall(true));
        findViewById(R.id.btnFriendBlock).setOnClickListener(v ->
                BlockFriendDialogFragment.newInstance(friendName)
                        .show(getSupportFragmentManager(), BlockFriendDialogFragment.TAG));
        findViewById(R.id.btnFriendRemove).setOnClickListener(v ->
                RemoveFriendDialogFragment.newInstance(friendName)
                        .show(getSupportFragmentManager(), RemoveFriendDialogFragment.TAG));
        findViewById(R.id.btnFriendUnblock).setOnClickListener(v ->
                UnblockFriendDialogFragment.newInstance(friendName)
                        .show(getSupportFragmentManager(), UnblockFriendDialogFragment.TAG));

        if (blocked) applyBlockedState();

        setupInsets();
        observeViewModel();
        loadFriendDetails(blocked);
    }

    private void loadFriendDetails(boolean alreadyBlockedHint) {
        if (TextUtils.isEmpty(friendUid)) return;
        if (!alreadyBlockedHint) {
            contactViewModel.checkFriendshipStatus(friendUid);
        }
        ChatRepository.getInstance().getUserById(friendUid, new AuthCallback<User>() {
            @Override
            public void onSuccess(User user) {
                if (user == null || isFinishing() || isDestroyed()) return;
                if (!TextUtils.isEmpty(user.getDisplayName())) {
                    friendName = user.getDisplayName();
                    ((TextView) findViewById(R.id.tvFriendInitials)).setText(FriendRequestsAdapter.initialsOf(friendName));
                    ((TextView) findViewById(R.id.tvFriendName)).setText(friendName);
                }
                if (!alreadyBlockedHint && !TextUtils.isEmpty(user.getBio())) {
                    TextView tvBio = findViewById(R.id.tvFriendBio);
                    tvBio.setText(user.getBio());
                    tvBio.setVisibility(View.VISIBLE);
                }
                if (!alreadyBlockedHint) {
                    ((TextView) findViewById(R.id.tvFriendStatus)).setText(
                            user.isOnline() ? R.string.friend_profile_online : R.string.friend_profile_offline);
                    findViewById(R.id.vFriendOnlineDot).setVisibility(user.isOnline() ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onFailure(String errorMessage) {
            }
        });
    }

    private void observeViewModel() {
        contactViewModel.getFriendshipStatusState().observe(this, state -> {
            if (state == null || state.getStatus() != AuthState.Status.SUCCESS) return;
            Friendship f = state.getData();
            if (f != null && Friendship.STATUS_BLOCKED.equals(f.getStatus())) {
                applyBlockedState();
            }
        });

        contactViewModel.getActionState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.SUCCESS && pendingFinishOnAction) {
                pendingFinishOnAction = false;
                contactViewModel.resetActionState();
                finish();
            } else if (state.getStatus() == AuthState.Status.ERROR) {
                pendingFinishOnAction = false;
                if (!TextUtils.isEmpty(state.getErrorMessage())) {
                    Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
                }
                contactViewModel.resetActionState();
            }
        });
    }

    private void openChat() {
        if (TextUtils.isEmpty(friendUid)) return; // chạy preview: không có uid
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, friendUid);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, friendName);
        startActivity(intent);
    }

    private void startCall(boolean isVideo) {
        if (TextUtils.isEmpty(friendUid)) return;
        ZegoSendCallInvitationButton button = new ZegoSendCallInvitationButton(this);
        if (isVideo) {
            ZegoCallHelper.setupVideoCallButton(button, friendUid, friendName);
        } else {
            ZegoCallHelper.setupVoiceCallButton(button, friendUid, friendName);
        }
        button.performClick();
    }

    /** Frame friend_profile_blocked: avatar trơn, nút mờ, thay block/remove bằng unblock. */
    private void applyBlockedState() {
        int muted = ContextCompat.getColor(this, R.color.friend_blocked_muted);

        ((TextView) findViewById(R.id.tvFriendTagline)).setText(R.string.blocked_people_tagline);
        findViewById(R.id.tvFriendInitials).setBackgroundResource(R.drawable.bg_add_friend_avatar);
        findViewById(R.id.vFriendOnlineDot).setVisibility(View.GONE);

        TextView status = findViewById(R.id.tvFriendStatus);
        status.setText(R.string.friend_profile_blocked_status);
        status.setTextColor(muted);

        findViewById(R.id.tvFriendAboutLabel).setVisibility(View.VISIBLE);
        TextView about = findViewById(R.id.tvFriendSince);
        about.setVisibility(View.VISIBLE);
        about.setText(R.string.friend_profile_blocked_about);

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
        if (TextUtils.isEmpty(friendUid)) {
            finish();
            return;
        }
        pendingFinishOnAction = true;
        contactViewModel.blockUser(friendUid);
    }

    @Override
    public void onUnblockConfirmed() {
        if (TextUtils.isEmpty(friendUid)) {
            finish();
            return;
        }
        pendingFinishOnAction = true;
        contactViewModel.unblockUser(friendUid);
    }

    @Override
    public void onRemoveConfirmed() {
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me == null || TextUtils.isEmpty(friendUid)) { // preview: chỉ đóng màn
            finish();
            return;
        }
        String friendshipId = ContactRepository.getCompositeFriendshipId(me.getUid(), friendUid);
        ContactRepository.getInstance().removeFriendship(friendshipId, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                finish(); // danh bạ tự cập nhật nhờ listener realtime
            }

            @Override
            public void onFailure(String errorMessage) {
                Toast.makeText(FriendProfileActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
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