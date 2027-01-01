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

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.ContactRepository;
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.ui.chat.ChatActivity;
import com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.SwitchCompat;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.ui.profile.LockPinActivity;
import com.group12.chatly.utils.ChatLockManager;
import com.group12.chatly.utils.ChatMuteManager;
import com.group12.chatly.utils.PinManager;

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

    private String friendUid;
    private String friendName;

    public static final String EXTRA_FROM_CHAT = "extra_from_chat";

    private String myUid, chatId;
    private SwitchCompat swLock;
    private boolean updatingLockUi = false;

    private com.google.firebase.firestore.ListenerRegistration userListener;

    private final ActivityResultLauncher<Intent> lockEnableLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK) ChatLockManager.setLocked(this, myUid, chatId, true);
                refreshLockSwitch();
            });

    private final ActivityResultLauncher<Intent> lockDisableLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK) ChatLockManager.setLocked(this, myUid, chatId, false);
                refreshLockSwitch();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_profile);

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

        myUid = AuthRepository.getInstance().getCurrentUserId();
        chatId = (myUid != null && friendUid != null)
                ? ChatRepository.getDirectChatId(myUid, friendUid) : null;
        View cardLock = findViewById(R.id.cardFriendLock);
        cardLock.setVisibility(chatId == null || blocked ? View.GONE : View.VISIBLE);
        swLock = findViewById(R.id.swFriendLock);
        View btnMedia = findViewById(R.id.btnFriendMedia);
        btnMedia.setVisibility(chatId == null ? View.GONE : View.VISIBLE);
        btnMedia.setOnClickListener(v -> {
            if (ChatLockManager.isLocked(this, myUid, chatId)) {
                Toast.makeText(this, "This chat is locked", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(this, com.group12.chatly.ui.chat.ChatMediaGalleryActivity.class)
                    .putExtra("extra_chat_id", chatId));
        });
        SwitchCompat swNotify = findViewById(R.id.swFriendNotifications);
        swNotify.setChecked(!ChatMuteManager.isMuted(this, myUid, chatId));
        swNotify.setOnCheckedChangeListener((b, checked) ->
                ChatMuteManager.setMuted(this, myUid, chatId, !checked));
        refreshLockSwitch();
        swLock.setOnCheckedChangeListener((b, checked) -> {
            if (updatingLockUi || chatId == null) return;
            if (checked) {
                if (PinManager.getInstance(this).hasPin()) {
                    ChatLockManager.setLocked(this, myUid, chatId, true);
                } else {
                    lockEnableLauncher.launch(pinIntent(LockPinActivity.MODE_CREATE));
                }
            } else {
                lockDisableLauncher.launch(pinIntent(LockPinActivity.MODE_VERIFY));
            }
        });

        if (blocked) {
            applyBlockedState();
        } else if (myUid != null && friendUid != null) {
            // Mở từ chat/danh bạ: tự kiểm tra mình đã chặn người này chưa
            ContactRepository.getInstance().getFriendship(myUid, friendUid, new AuthCallback<Friendship>() {
                @Override
                public void onSuccess(Friendship f) {
                    if (f != null && Friendship.STATUS_BLOCKED.equals(f.getStatus())
                            && myUid.equals(f.getRequesterId()) && !isFinishing()) {
                        cardLock.setVisibility(View.GONE);
                        applyBlockedState();
                    }
                }

                @Override
                public void onFailure(String errorMessage) { }
            });
        }

        setupInsets();

        if (friendUid != null && !blocked) {
            userListener = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users").document(friendUid)
                    .addSnapshotListener(this, (doc, e) -> {
                        if (doc == null || !doc.exists()) return;
                        boolean on = Boolean.TRUE.equals(doc.getBoolean("isOnline"));
                        ((TextView) findViewById(R.id.tvFriendStatus)).setText(
                                on ? R.string.friend_profile_online : R.string.friend_profile_offline);
                        findViewById(R.id.vFriendOnlineDot).setVisibility(on ? View.VISIBLE : View.GONE);
                        String url = doc.getString("avatarUrl");
                        if (url != null && !url.isEmpty()) {
                            android.widget.ImageView iv = findViewById(R.id.ivFriendAvatar);
                            iv.setVisibility(View.VISIBLE);
                            com.bumptech.glide.Glide.with(this).load(url).circleCrop().into(iv);
                        }
                    });
        }
    }

    private void openChat() {
        if (getIntent().getBooleanExtra(EXTRA_FROM_CHAT, false)) { finish(); return; }
        if (TextUtils.isEmpty(friendUid)) return; // chạy preview: không có uid
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, friendUid);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, friendName);
        startActivity(intent);
    }

    private void refreshLockSwitch() {
        updatingLockUi = true;
        swLock.setChecked(chatId != null && ChatLockManager.isLocked(this, myUid, chatId));
        updatingLockUi = false;
    }

    private Intent pinIntent(int mode) {
        return new Intent(this, LockPinActivity.class).putExtra(LockPinActivity.EXTRA_MODE, mode);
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

        if (userListener != null) userListener.remove();
        findViewById(R.id.ivFriendAvatar).setVisibility(View.GONE);

        findViewById(R.id.btnFriendMedia).setVisibility(View.GONE);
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
        if (myUid == null || TextUtils.isEmpty(friendUid)) return;
        ContactRepository.getInstance().blockUser(myUid, friendUid, closeOnDone());
    }

    @Override
    public void onUnblockConfirmed() {
        if (myUid == null || TextUtils.isEmpty(friendUid)) return;
        ContactRepository.getInstance().unblockUser(myUid, friendUid, closeOnDone());
    }

    private AuthCallback<Void> closeOnDone() {
        return new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                finish();
            }

            @Override
            public void onFailure(String errorMessage) {
                Toast.makeText(FriendProfileActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        };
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