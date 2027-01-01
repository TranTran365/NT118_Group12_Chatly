package com.group12.chatly.ui.chat;

import android.content.Context;
import com.group12.chatly.ui.contacts.FriendProfileActivity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import android.content.Intent;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.group12.chatly.ui.profile.LockPinActivity;
import com.group12.chatly.utils.ChatLockManager;
import com.group12.chatly.utils.PinManager;

import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.ContactRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Message;

import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.data.repository.CallRepository;
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.ui.call.OutgoingCallActivity;
import com.group12.chatly.ui.call.OutgoingVideoCallActivity;
import com.group12.chatly.ui.contacts.GroupInfoActivity;
import com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton;

import java.util.List;
public class ChatActivity extends AppCompatActivity implements AttachmentBottomSheet.Listener {

    public static final String EXTRA_TARGET_USER_ID = "extra_target_user_id";
    public static final String EXTRA_TARGET_USER_NAME = "extra_target_user_name";
    /** Mở chat nhóm: truyền chatId + tên nhóm (không truyền TARGET_USER_ID). */
    public static final String EXTRA_CHAT_ID = "extra_chat_id";
    public static final String EXTRA_IS_GROUP = "extra_is_group";
    public static final String EXTRA_GROUP_NAME = "extra_group_name";

    private static final long TYPING_THROTTLE_MS = 2500; // đang gõ: ghi tối đa 1 lần / 2,5s
    private static final long TYPING_IDLE_MS = 3000;     // ngừng gõ 3s thì tắt
    private static final long TYPING_EXPIRE_MS = 6000;   // người kia im 6s thì tự ẩn "typing…"

    private String currentUserId;
    private String currentUserName = "";
    private String currentUserAvatar = "";
    private String targetUserId;
    private String targetUserName;
    private boolean isGroup;
    private String chatId;

    public static volatile String activeChatId;

    private boolean targetOnline;

    private RecyclerView rcvMessages;
    private EditText etMessage;
    private ImageButton btnSend, btnBack, btnMic;
    private ImageView btnCamera;
    private TextView tvUserName, tvUserStatus;
    private View btnScrollBottom;

    private MessageAdapter messageAdapter;
    private ChatMediaController mediaController;
    private ChatRepository chatRepository;
    private ListenerRegistration messageListenerRegistration;
    private ListenerRegistration chatListenerRegistration;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable stopTypingRunnable = this::stopTyping;
    private final Runnable hideTypingRunnable = () -> showTypingStatus(false);

    // Trạng thái gõ của mình
    private boolean iAmTyping = false;
    private long lastTypingSentAt = 0;

    // Trạng thái gõ của người kia
    private boolean typingBaselineSet = false;
    private long lastOtherTypingMillis = 0;

    private ImageView btnAttachment;
    private EmojiPickerController emojiPicker;

    // Nhóm
    private List<String> loadedParticipants;
    private final Map<String, MessageAdapter.Member> members = new HashMap<>();
    private final Set<String> typingUids = new LinkedHashSet<>();
    private final Map<String, Long> lastTypingAt = new HashMap<>();
    private final Map<String, Runnable> typingExpiry = new HashMap<>();
    private boolean groupTypingBaselineSet = false;

    private static final String STATE_UNLOCKED = "state_chat_unlocked";
    private boolean unlocked = true;

    private String replyTo;

    void toggleTranslation(String messageId, String text) {
        messageAdapter.toggleTranslation(messageId, text, this);
    }

    boolean isTranslated(String messageId) {
        return messageAdapter.isTranslated(messageId);
    }

    public void startReply(String text) {
        replyTo = text.length() > 80 ? text.substring(0, 80) + "…" : text;
        TextView bar = findViewById(R.id.tvReplyBar);
        bar.setText("↩ " + replyTo + "   ✕");
        bar.setVisibility(View.VISIBLE);
        bar.setOnClickListener(v -> cancelReply());
        etMessage.requestFocus();
    }

    private void cancelReply() {
        replyTo = null;
        findViewById(R.id.tvReplyBar).setVisibility(View.GONE);
    }

    private final ActivityResultLauncher<Intent> unlockLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    unlocked = true;
                    View root = findViewById(R.id.rootChat);
                    if (root != null) root.setVisibility(View.VISIBLE);
                    chatRepository.markAsRead(chatId, currentUserId);
                } else {
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));
        setContentView(R.layout.activity_chat);

        View rootChat = findViewById(R.id.rootChat);
        if (rootChat != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootChat, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(0, bars.top, 0, 0);
                return insets;
            });
        }

        currentUserId = AuthRepository.getInstance().getCurrentUserId();
        targetUserId = getIntent().getStringExtra(EXTRA_TARGET_USER_ID);
        targetUserName = getIntent().getStringExtra(EXTRA_TARGET_USER_NAME);

        String groupChatId = getIntent().getStringExtra(EXTRA_CHAT_ID);
        isGroup = groupChatId != null;
        if (isGroup) {
            targetUserName = getIntent().getStringExtra(EXTRA_GROUP_NAME);
        }

        if (currentUserId == null || (targetUserId == null && !isGroup)) {
            Toast.makeText(this, "User information missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        chatId = isGroup ? groupChatId : ChatRepository.getDirectChatId(currentUserId, targetUserId);
        chatRepository = ChatRepository.getInstance();

        boolean restoredUnlocked = savedInstanceState != null
                && savedInstanceState.getBoolean(STATE_UNLOCKED, false); // xoay màn hình không hỏi lại
        if (!restoredUnlocked && ChatLockManager.isLocked(this, currentUserId, chatId)) {
            if (PinManager.getInstance(this).hasPin()) {
                unlocked = false;
                if (rootChat != null) rootChat.setVisibility(View.INVISIBLE);
                unlockLauncher.launch(new Intent(this, LockPinActivity.class)
                        .putExtra(LockPinActivity.EXTRA_MODE, LockPinActivity.MODE_VERIFY));
            } else {
                ChatLockManager.clearAll(this); // PIN không còn thì không để người dùng kẹt
            }
        }

        initViews();
        setupRecyclerView();
        mediaController = new ChatMediaController(this, savedInstanceState, chatId, currentUserId,
                targetUserId, chatRepository, messageAdapter);
        AuthRepository.getInstance().getCurrentUserProfile(new AuthCallback<User>() {
            @Override public void onSuccess(User user) {
                if (user == null || isFinishing() || isDestroyed()) return;
                currentUserName = user.getDisplayName() == null ? "" : user.getDisplayName();
                currentUserAvatar = user.getAvatarUrl() == null ? "" : user.getAvatarUrl();
                if (mediaController != null) mediaController.setSenderProfile(currentUserName, currentUserAvatar);
            }
            @Override public void onFailure(String errorMessage) { }
        });
        setupListeners();
        listenMessages();
        listenChatState();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (emojiPicker != null && emojiPicker.isShowing()) {
                    emojiPicker.hide();
                } else if (mediaController != null && mediaController.cancelRecording()) {
                    // The recording was discarded.
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void initViews() {
        rcvMessages = findViewById(R.id.rcvMessages);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        btnBack = findViewById(R.id.btnBack);
        btnMic = findViewById(R.id.btnMic);
        btnCamera = findViewById(R.id.btnCamera);
        tvUserName = findViewById(R.id.tvUserName);
        tvUserStatus = findViewById(R.id.tvUserStatus);
        btnAttachment = findViewById(R.id.btnAttachment);
        btnScrollBottom = findViewById(R.id.btnScrollBottom);

        tvUserName.setText(targetUserName != null ? targetUserName : "User");
        if (isGroup) {
            tvUserStatus.setText("");
        } else {
            tvUserStatus.setText(R.string.chat_status_online);
        }

        ImageView imgAvatar = findViewById(R.id.imgAvatar);
        if (!isGroup) chatRepository.getUserById(targetUserId, new AuthCallback<com.group12.chatly.data.model.User>() {
            @Override
            public void onSuccess(com.group12.chatly.data.model.User user) {
                targetOnline = user.isOnline();
                if (user != null && !isFinishing() && !isDestroyed()) {
                    if (!TextUtils.isEmpty(user.getDisplayName())) {
                        tvUserName.setText(user.getDisplayName());
                    }
                    if (!TextUtils.isEmpty(user.getAvatarUrl()) && imgAvatar != null) {
                        com.bumptech.glide.Glide.with(ChatActivity.this)
                                .load(user.getAvatarUrl())
                                .circleCrop()
                                .into(imgAvatar);
                    }
                }
            }

            @Override
            public void onFailure(String errorMessage) {
            }
        });

        emojiPicker = new EmojiPickerController(findViewById(R.id.layoutEmojiPicker), etMessage);
    }

    private void toggleEmojiPicker() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (emojiPicker.isShowing()) {
            emojiPicker.hide();
            etMessage.requestFocus();
            if (imm != null) {
                imm.showSoftInput(etMessage, InputMethodManager.SHOW_IMPLICIT);
            }
        } else {
            if (imm != null) {
                imm.hideSoftInputFromWindow(etMessage.getWindowToken(), 0);
            }
            emojiPicker.show();
        }
    }

    private void setupRecyclerView() {
        messageAdapter = new MessageAdapter(currentUserId);
        messageAdapter.setGroupMode(isGroup);
        messageAdapter.setOnMessageClickListener(message ->
                MessageActionsDialogFragment.newInstance(chatId, message, currentUserId)
                        .show(getSupportFragmentManager(), MessageActionsDialogFragment.TAG));

        messageAdapter.setOnMediaClickListener(message -> {
            if (mediaController != null) mediaController.onMediaClick(message);
        });

        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        rcvMessages.setLayoutManager(layoutManager);
        rcvMessages.setAdapter(messageAdapter);

        if (btnScrollBottom != null) {
            btnScrollBottom.setOnClickListener(v -> {
                rcvMessages.smoothScrollToPosition(messageAdapter.getItemCount() - 1);
                btnScrollBottom.setVisibility(View.GONE);
                if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                    chatRepository.markAsRead(chatId, currentUserId);
                }
            });
        }

        rcvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (btnScrollBottom != null && !recyclerView.canScrollVertically(1)) {
                    // Chỉ gọi markAsRead nếu nút "New message" đang hiện
                    if (btnScrollBottom.getVisibility() == View.VISIBLE) {
                        btnScrollBottom.setVisibility(View.GONE);
                        if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                            chatRepository.markAsRead(chatId, currentUserId);
                        }
                    }
                }
            }
        });
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        View.OnClickListener openInfo;
        if (isGroup) {
            openInfo = v -> {
                Intent i = new Intent(this, GroupInfoActivity.class);
                i.putExtra(GroupInfoActivity.EXTRA_CHAT_ID, chatId);
                startActivity(i);
            };
        } else {
            openInfo = v -> {
                Intent i = new Intent(this, FriendProfileActivity.class);
                i.putExtra(FriendProfileActivity.EXTRA_UID, targetUserId);
                i.putExtra(FriendProfileActivity.EXTRA_NAME, tvUserName.getText().toString());
                i.putExtra(FriendProfileActivity.EXTRA_ONLINE, targetOnline);
                i.putExtra(FriendProfileActivity.EXTRA_FROM_CHAT, true);
                startActivity(i);
            };
        }
        findViewById(R.id.layoutChatAvatar).setOnClickListener(openInfo);
        findViewById(R.id.layoutChatTitle).setOnClickListener(openInfo);

        findViewById(R.id.btnCallVoice).setOnClickListener(v -> initiateCall(false));
        findViewById(R.id.btnCallVideo).setOnClickListener(v -> initiateCall(true));

        findViewById(R.id.btnEmoji).setOnClickListener(v -> toggleEmojiPicker());
        etMessage.setOnClickListener(v -> {
            if (emojiPicker != null && emojiPicker.isShowing()) {
                emojiPicker.hide();
            }
        });

        btnSend.setOnClickListener(v -> {
            String text = etMessage.getText().toString().trim();
            if (!TextUtils.isEmpty(text)) {
                sendMessageText(text);
            }
        });

        btnAttachment.setOnClickListener(v ->
                new AttachmentBottomSheet().show(getSupportFragmentManager(), AttachmentBottomSheet.TAG));

        // Gõ chữ -> báo "đang gõ" + hiện nút Send, giấu Camera & Mic; xóa hết/ô trống -> hiện Camera & Mic, giấu Send
        etMessage.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean hasText = s.toString().trim().length() > 0;
                btnSend.setVisibility(hasText ? View.VISIBLE : View.GONE);
                if (btnMic != null) btnMic.setVisibility(hasText ? View.GONE : View.VISIBLE);
                if (btnCamera != null) btnCamera.setVisibility(hasText ? View.GONE : View.VISIBLE);

                if (hasText) {
                    onUserTyping();
                } else {
                    stopTyping();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void sendMessageText(String text) {
        etMessage.setText(""); // ô trống -> TextWatcher tự tắt trạng thái gõ
        Message msg = Message.newText(currentUserId, currentUserName, currentUserAvatar, text);

        msg.setReplyTo(replyTo);
        cancelReply();

        chatRepository.sendMessage(chatId, targetUserId, msg, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                // Sent successfully
            }

            @Override
            public void onFailure(String errorMessage) {
                boolean denied = errorMessage != null && errorMessage.contains("PERMISSION_DENIED");
                Toast.makeText(ChatActivity.this, denied
                        ? "You can't send messages in this chat" : "Failed: " + errorMessage,
                        Toast.LENGTH_SHORT).show();
                etMessage.setText(text);
                etMessage.setSelection(text.length());
                if (msg.getReplyTo() != null) startReply(msg.getReplyTo());
            }
        });
    }

    private void initiateCall(boolean isVideo) {
        if (isGroup || TextUtils.isEmpty(targetUserId)) {
            Toast.makeText(this, R.string.chat_media_call_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        String peerName = !TextUtils.isEmpty(targetUserName)
                ? targetUserName : getString(R.string.chats_unknown_user);
        if (ZegoCallHelper.isInitialized()) {
            ZegoSendCallInvitationButton button = new ZegoSendCallInvitationButton(this);
            if (isVideo) ZegoCallHelper.setupVideoCallButton(button, targetUserId, peerName);
            else ZegoCallHelper.setupVoiceCallButton(button, targetUserId, peerName);
            button.performClick();
            return;
        }

        String callerName = !TextUtils.isEmpty(currentUserName)
                ? currentUserName : getString(R.string.chats_unknown_user);
        String callType = isVideo ? CallRepository.CALL_TYPE_VIDEO : CallRepository.CALL_TYPE_VOICE;
        CallRepository.getInstance().createCallRoom(currentUserId, callerName, targetUserId, peerName,
                callType, new AuthCallback<String>() {
                    @Override public void onSuccess(String callRoomId) {
                        if (isFinishing() || isDestroyed()) return;
                        Intent intent = new Intent(ChatActivity.this,
                                isVideo ? OutgoingVideoCallActivity.class : OutgoingCallActivity.class);
                        intent.putExtra("call_room_id", callRoomId);
                        intent.putExtra("callee_id", targetUserId);
                        intent.putExtra("callee_name", peerName);
                        startActivity(intent);
                    }
                    @Override public void onFailure(String errorMessage) {
                        Toast.makeText(ChatActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void listenMessages() {
        messageListenerRegistration = chatRepository.listenForMessages(chatId, new ChatRepository.MessagesListener() {
            @Override
            public void onMessagesUpdated(List<Message> messages) {
                boolean atBottom = !rcvMessages.canScrollVertically(1);
                boolean isFirstLoad = messageAdapter.getItemCount() == 0;

                messageAdapter.setMessages(messages);

                if (!messages.isEmpty()) {
                    Message last = messages.get(messages.size() - 1);
                    boolean isMyMessage = currentUserId.equals(last.getSenderId());

                    if (isFirstLoad) {
                        rcvMessages.scrollToPosition(messageAdapter.getItemCount() - 1);
                    } else if (atBottom || isMyMessage) {
                        rcvMessages.smoothScrollToPosition(messageAdapter.getItemCount() - 1);
                        if (btnScrollBottom != null) btnScrollBottom.setVisibility(View.GONE);
                    } else {
                        // Đang đọc tin cũ mà có tin mới tới -> hiện nút "New message ↓"
                        if (btnScrollBottom != null) btnScrollBottom.setVisibility(View.VISIBLE);
                    }

                    // Tin cuối là của người kia: coi như đã đọc nếu màn hình đang hiển thị VÀ đang ở đáy
                    if (!isMyMessage) {
                        if ((atBottom || isFirstLoad) && unlocked
                                && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                            chatRepository.markAsRead(chatId, currentUserId);
                        }
                        handler.removeCallbacks(hideTypingRunnable);
                        showTypingStatus(false);

                        if (isGroup) {
                            setGroupTyper(last.getSenderId(), false);
                            updateGroupTypingRow();
                        }


                    }
                }
            }

            @Override
            public void onError(String error) {
                Toast.makeText(ChatActivity.this, error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** Theo dõi document chat: người kia đã đọc đến đâu (✓✓) và có đang gõ không. */
    private void listenChatState() {
        chatListenerRegistration = chatRepository.listenForChat(chatId, (chat, fromCache) -> {
            if (isGroup) {
                if (!fromCache && (chat == null || !chat.getParticipants().contains(currentUserId))) {
                    finish(); // vừa bị xoá khỏi nhóm
                    return;
                }
                if (chat != null) {
                    bindGroupHeader(chat);
                    messageAdapter.setOtherReadAtMillis(minReadAtOfOthers(chat)); // ✓✓ khi TẤT CẢ đã đọc
                    if (!fromCache) handleGroupTyping(chat);
                }
                return;
            }
            long otherReadAt = chat == null ? 0 : chat.readAtMillisOf(targetUserId);
            messageAdapter.setOtherReadAtMillis(otherReadAt);

            // Dữ liệu từ bộ nhớ đệm có thể là "typing" cũ -> bỏ qua, chờ dữ liệu từ server
            if (!fromCache) {
                handleOtherTyping(chat == null ? 0 : chat.typingAtMillisOf(targetUserId));
            }
        });
    }

    /** Header chat nhóm: tên, số thành viên, ảnh nhóm. */
    private void bindGroupHeader(com.group12.chatly.data.model.Chat chat) {
        if (isFinishing() || isDestroyed()) return;

        if (!TextUtils.isEmpty(chat.getName())) {
            tvUserName.setText(chat.getName());
        }
        int memberCount = chat.getParticipants() == null ? 0 : chat.getParticipants().size();
        tvUserStatus.setText(getResources().getQuantityString(
                R.plurals.group_chat_member_count, memberCount, memberCount));

        ImageView imgAvatar = findViewById(R.id.imgAvatar);
        if (imgAvatar != null && !TextUtils.isEmpty(chat.getAvatarUrl())) {
            com.bumptech.glide.Glide.with(this)
                    .load(chat.getAvatarUrl())
                    .circleCrop()
                    .into(imgAvatar);
        }

        List<String> parts = chat.getParticipants();
        if (parts != null && !parts.equals(loadedParticipants)) {
            loadedParticipants = new ArrayList<>(parts);
            ContactRepository.getInstance().getUsersByIds(parts, new AuthCallback<List<User>>() {
                @Override
                public void onSuccess(List<User> users) {
                    if (isFinishing() || isDestroyed()) return;
                    Map<String, MessageAdapter.Member> map = new HashMap<>();
                    for (User u : users) {
                        map.put(u.getUserId(), new MessageAdapter.Member(u.getDisplayName(), u.getAvatarUrl()));
                    }
                    members.clear();
                    members.putAll(map);
                    messageAdapter.setMembers(map);
                    updateGroupTypingRow();
                }

                @Override
                public void onFailure(String errorMessage) { }
            });
        }
    }

    private long minReadAtOfOthers(Chat chat) {
        long min = Long.MAX_VALUE;
        for (String uid : chat.getParticipants()) {
            if (uid.equals(currentUserId)) continue;
            min = Math.min(min, chat.readAtMillisOf(uid));
        }
        return min == Long.MAX_VALUE ? 0 : min;
    }

    private void handleGroupTyping(Chat chat) {
        boolean baseline = !groupTypingBaselineSet; // lần đầu chỉ lấy mốc, tránh hiện typing cũ
        groupTypingBaselineSet = true;
        for (String uid : chat.getParticipants()) {
            if (uid.equals(currentUserId)) continue;
            long t = chat.typingAtMillisOf(uid);
            Long prev = lastTypingAt.put(uid, t);
            if (baseline) continue;
            if (t == 0) setGroupTyper(uid, false);
            else if (prev == null || t != prev) setGroupTyper(uid, true);
        }
        updateGroupTypingRow();
    }

    private void setGroupTyper(String uid, boolean typing) {
        Runnable old = typingExpiry.remove(uid);
        if (old != null) handler.removeCallbacks(old);
        if (!typing) { typingUids.remove(uid); return; }
        typingUids.add(uid);
        Runnable expire = () -> {
            typingUids.remove(uid);
            typingExpiry.remove(uid);
            updateGroupTypingRow();
        };
        typingExpiry.put(uid, expire);
        handler.postDelayed(expire, TYPING_EXPIRE_MS);
    }

    private void updateGroupTypingRow() {
        View row = findViewById(R.id.layoutGroupTyping);
        if (typingUids.isEmpty()) { row.setVisibility(View.GONE); return; }

        List<String> names = new ArrayList<>();
        for (String uid : typingUids) {
            MessageAdapter.Member m = members.get(uid);
            names.add(m != null && m.name != null ? m.name : "…");
        }
        String text;
        if (names.size() == 1) text = getString(R.string.group_typing_one, names.get(0));
        else if (names.size() == 2) text = getString(R.string.group_typing_two, names.get(0), names.get(1));
        else text = getString(R.string.group_typing_many, names.get(0), names.size() - 1);
        ((TextView) findViewById(R.id.tvGroupTyping)).setText(text);

        MessageAdapter.bindAvatar(findViewById(R.id.tvGroupTypingInitials),
                findViewById(R.id.ivGroupTyping), members.get(typingUids.iterator().next()), names.get(0));

        boolean atBottom = !rcvMessages.canScrollVertically(1);
        row.setVisibility(View.VISIBLE);
        if (atBottom && messageAdapter.getItemCount() > 0) {
            rcvMessages.post(() -> rcvMessages.scrollToPosition(messageAdapter.getItemCount() - 1));
        }
    }

    // ---------- Typing: phía người gõ ----------

    private void onUserTyping() {
        long now = SystemClock.elapsedRealtime();
        if (!iAmTyping || now - lastTypingSentAt >= TYPING_THROTTLE_MS) {
            chatRepository.setTyping(chatId, currentUserId, true);
            lastTypingSentAt = now;
            iAmTyping = true;
        }
        handler.removeCallbacks(stopTypingRunnable);
        handler.postDelayed(stopTypingRunnable, TYPING_IDLE_MS);
    }

    private void stopTyping() {
        handler.removeCallbacks(stopTypingRunnable);
        if (chatRepository == null) return;
        if (iAmTyping) {
            iAmTyping = false;
            chatRepository.setTyping(chatId, currentUserId, false);
        }
    }

    // ---------- Typing: phía người xem ----------

    private void handleOtherTyping(long typingMillis) {
        // Lần đầu: chỉ ghi nhận mốc ban đầu, không hiện (có thể là giá trị cũ)
        if (!typingBaselineSet) {
            typingBaselineSet = true;
            lastOtherTypingMillis = typingMillis;
            return;
        }

        if (typingMillis == 0) { // người kia đã tắt
            lastOtherTypingMillis = 0;
            handler.removeCallbacks(hideTypingRunnable);
            showTypingStatus(false);
            return;
        }

        if (typingMillis != lastOtherTypingMillis) { // có lần "đang gõ" mới
            lastOtherTypingMillis = typingMillis;
            showTypingStatus(true);
            handler.removeCallbacks(hideTypingRunnable);
            handler.postDelayed(hideTypingRunnable, TYPING_EXPIRE_MS);
        }
    }

    private void showTypingStatus(boolean typing) {
        if (isGroup) return; // nhóm: dòng status là số thành viên, không phải online/typing
        tvUserStatus.setText(typing
                ? R.string.chat_status_typing
                : R.string.chat_status_online);

        if (messageAdapter == null) return;
        // Đang ở cuối danh sách thì cuộn theo để thấy bong bóng; đang đọc tin cũ thì không kéo đi
        boolean atBottom = !rcvMessages.canScrollVertically(1);
        messageAdapter.setTyping(typing);
        if (typing && atBottom) {
            rcvMessages.scrollToPosition(messageAdapter.getItemCount() - 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (chatRepository != null && unlocked) chatRepository.markAsRead(chatId, currentUserId);
        activeChatId = chatId;
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopTyping(); // rời màn hình là tắt "đang gõ"
        activeChatId = null;
    }

    @Override
    protected void onStop() {
        if (mediaController != null) mediaController.onStop();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        if (mediaController != null) mediaController.saveState(outState);
        super.onSaveInstanceState(outState);

        outState.putBoolean(STATE_UNLOCKED, unlocked);
    }

    @Override
    protected void onDestroy() {
        if (mediaController != null) mediaController.onDestroy();
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (messageListenerRegistration != null) {
            messageListenerRegistration.remove();
        }
        if (chatListenerRegistration != null) {
            chatListenerRegistration.remove();
        }
    }

    @Override
    public void onAttachmentOption(AttachmentBottomSheet.Option option) {
        if (mediaController != null) mediaController.onAttachmentOption(option);
    }
}
