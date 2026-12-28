package com.group12.chatly.ui.chat;

import android.content.Context;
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

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.Message;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.CallRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.data.repository.ContactRepository;
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.ui.call.OutgoingCallActivity;
import com.group12.chatly.ui.call.OutgoingVideoCallActivity;
import com.zegocloud.uikit.prebuilt.call.invite.widget.ZegoSendCallInvitationButton;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public class ChatActivity extends AppCompatActivity implements AttachmentBottomSheet.Listener {

    public static final String EXTRA_TARGET_USER_ID = "extra_target_user_id";
    public static final String EXTRA_TARGET_USER_NAME = "extra_target_user_name";
    public static final String EXTRA_CHAT_ID = "extra_chat_id";
    public static final String EXTRA_IS_GROUP = "extra_is_group";
    public static final String EXTRA_GROUP_NAME = "extra_group_name";

    private static final long TYPING_THROTTLE_MS = 2500; // đang gõ: ghi tối đa 1 lần / 2,5s
    private static final long TYPING_IDLE_MS = 3000;     // ngừng gõ 3s thì tắt
    private static final long TYPING_EXPIRE_MS = 6000;   // người kia im 6s thì tự ẩn "typing…"
    private static final int INITIAL_MESSAGE_PAGE_SIZE = 50;
    private static final int HISTORY_PAGE_SIZE = 30;

    private String currentUserId;
    private String currentUserName = "";
    private String currentUserAvatar = "";
    private String targetUserId;
    private String targetUserName;
    private String chatId;
    private boolean isGroup = false;
    private boolean isPeerOnline = false;
    private boolean isChatBlocked = false;
    private List<String> groupParticipantIds = new ArrayList<>();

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
    private ListenerRegistration peerListenerRegistration;

    private DocumentSnapshot oldestLoadedDoc;
    private boolean hasMoreHistory = true;
    private boolean isLoadingMoreHistory = false;
    private final List<Message> historicalMessages = new ArrayList<>();
    private final List<Message> liveMessages = new ArrayList<>();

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
        String extraChatId = getIntent().getStringExtra(EXTRA_CHAT_ID);
        isGroup = getIntent().getBooleanExtra(EXTRA_IS_GROUP, false);
        String groupName = getIntent().getStringExtra(EXTRA_GROUP_NAME);

        if (currentUserId == null || (!isGroup && targetUserId == null) || (isGroup && TextUtils.isEmpty(extraChatId))) {
            Toast.makeText(this, "User information missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (isGroup) {
            chatId = extraChatId;
            if (!TextUtils.isEmpty(groupName)) {
                targetUserName = groupName;
            }
        } else {
            chatId = !TextUtils.isEmpty(extraChatId)
                    ? extraChatId
                    : ChatRepository.getDirectChatId(currentUserId, targetUserId);
        }
        chatRepository = ChatRepository.getInstance();

        initViews();
        setupRecyclerView();
        mediaController = new ChatMediaController(this, savedInstanceState, chatId, currentUserId,
                targetUserId, chatRepository, messageAdapter);
        loadCurrentUserProfile();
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

        tvUserName.setText(targetUserName != null ? targetUserName : (isGroup ? "Group" : "User"));
        tvUserStatus.setText(isGroup ? "" : getString(R.string.chat_status_online));

        ImageView imgAvatar = findViewById(R.id.imgAvatar);
        if (isGroup) {
            chatRepository.getChatById(chatId, new AuthCallback<com.group12.chatly.data.model.Chat>() {
                @Override
                public void onSuccess(com.group12.chatly.data.model.Chat chat) {
                    if (chat == null || isFinishing() || isDestroyed()) return;
                    if (chat.getParticipants() != null) {
                        groupParticipantIds = new java.util.ArrayList<>(chat.getParticipants());
                        tvUserStatus.setText(getResources().getQuantityString(
                                R.plurals.create_group_people_count,
                                groupParticipantIds.size(), groupParticipantIds.size()));
                    }
                    if (!TextUtils.isEmpty(chat.getName())) {
                        tvUserName.setText(chat.getName());
                    }
                    if (!TextUtils.isEmpty(chat.getAvatarUrl()) && imgAvatar != null) {
                        com.bumptech.glide.Glide.with(ChatActivity.this)
                                .load(chat.getAvatarUrl())
                                .circleCrop()
                                .into(imgAvatar);
                    }
                }

                @Override
                public void onFailure(String errorMessage) {
                }
            });
        } else {
            peerListenerRegistration = AuthRepository.getInstance().listenUserById(targetUserId,
                    new AuthCallback<User>() {
                        @Override
                        public void onSuccess(User user) {
                            if (user == null || isFinishing() || isDestroyed()) return;
                            isPeerOnline = user.isOnline();
                            if (!TextUtils.isEmpty(user.getDisplayName())) {
                                targetUserName = user.getDisplayName();
                                tvUserName.setText(targetUserName);
                            }
                            if (!TextUtils.isEmpty(user.getAvatarUrl()) && imgAvatar != null) {
                                com.bumptech.glide.Glide.with(ChatActivity.this)
                                        .load(user.getAvatarUrl())
                                        .circleCrop()
                                        .into(imgAvatar);
                            }
                            updateIdleStatusText();
                        }

                        @Override
                        public void onFailure(String errorMessage) {
                        }
                    });
        }

        emojiPicker = new EmojiPickerController(findViewById(R.id.layoutEmojiPicker), etMessage);
    }

    private void loadCurrentUserProfile() {
        AuthRepository.getInstance().getCurrentUserProfile(new AuthCallback<User>() {
            @Override
            public void onSuccess(User user) {
                if (user == null || isFinishing() || isDestroyed()) return;
                currentUserName = user.getDisplayName() != null ? user.getDisplayName() : "";
                currentUserAvatar = user.getAvatarUrl() != null ? user.getAvatarUrl() : "";
                if (mediaController != null) {
                    mediaController.setSenderProfile(currentUserName, currentUserAvatar);
                }
            }

            @Override
            public void onFailure(String errorMessage) {
            }
        });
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
                if (dy < 0 && !recyclerView.canScrollVertically(-1)
                        && hasMoreHistory && !isLoadingMoreHistory && oldestLoadedDoc != null) {
                    loadOlderMessages();
                }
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

    private void initiateCall(boolean isVideo) {
        if (isGroup || TextUtils.isEmpty(targetUserId)) {
            Toast.makeText(this, R.string.chat_media_call_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        if (isChatBlocked) {
            Toast.makeText(this, R.string.friend_profile_blocked_about, Toast.LENGTH_SHORT).show();
            return;
        }
        String peerName = !TextUtils.isEmpty(targetUserName) ? targetUserName : getString(R.string.chats_unknown_user);
        if (ZegoCallHelper.isInitialized()) {
            ZegoSendCallInvitationButton button = new ZegoSendCallInvitationButton(this);
            if (isVideo) {
                ZegoCallHelper.setupVideoCallButton(button, targetUserId, peerName);
            } else {
                ZegoCallHelper.setupVoiceCallButton(button, targetUserId, peerName);
            }
            button.performClick();
            return;
        }

        String callerName = !TextUtils.isEmpty(currentUserName) ? currentUserName : getString(R.string.chats_unknown_user);
        String callType = isVideo ? CallRepository.CALL_TYPE_VIDEO : CallRepository.CALL_TYPE_VOICE;
        CallRepository.getInstance().createCallRoom(currentUserId, callerName, targetUserId, peerName, callType,
                new AuthCallback<String>() {
                    @Override
                    public void onSuccess(String callRoomId) {
                        if (isFinishing() || isDestroyed()) return;
                        Intent intent = new Intent(ChatActivity.this,
                                isVideo ? OutgoingVideoCallActivity.class : OutgoingCallActivity.class);
                        intent.putExtra("call_room_id", callRoomId);
                        intent.putExtra("callee_id", targetUserId);
                        intent.putExtra("callee_name", peerName);
                        startActivity(intent);
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        Toast.makeText(ChatActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void sendMessageText(String text) {
        if (isChatBlocked) {
            Toast.makeText(this, R.string.friend_profile_blocked_about, Toast.LENGTH_SHORT).show();
            return;
        }
        etMessage.setText(""); // ô trống -> TextWatcher tự tắt trạng thái gõ
        Message msg = Message.newText(currentUserId, currentUserName, currentUserAvatar, text);

        AuthCallback<Void> sendCallback = new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                // Sent successfully
            }

            @Override
            public void onFailure(String errorMessage) {
                Toast.makeText(ChatActivity.this, "Failed: " + errorMessage, Toast.LENGTH_SHORT).show();
                etMessage.setText(text);
                etMessage.setSelection(text.length());
            }
        };

        if (isGroup) {
            chatRepository.sendGroupMessage(chatId, groupParticipantIds, msg, sendCallback);
        } else {
            chatRepository.sendMessage(chatId, targetUserId, msg, sendCallback);
        }
    }

    private void listenMessages() {
        messageListenerRegistration = chatRepository.listenRecentMessages(chatId, INITIAL_MESSAGE_PAGE_SIZE,
                new ChatRepository.RecentMessagesListener() {
                    @Override
                    public void onMessagesUpdated(List<Message> messages, DocumentSnapshot oldestDoc) {
                        boolean atBottom = !rcvMessages.canScrollVertically(1);
                        boolean isFirstLoad = messageAdapter.getItemCount() == 0;

                        if (oldestLoadedDoc == null && oldestDoc != null) {
                            oldestLoadedDoc = oldestDoc;
                            hasMoreHistory = messages.size() >= INITIAL_MESSAGE_PAGE_SIZE;
                        }

                        liveMessages.clear();
                        liveMessages.addAll(messages);
                        List<Message> merged = mergeMessages(historicalMessages, liveMessages);
                        messageAdapter.setMessages(merged);

                        if (!merged.isEmpty()) {
                            Message last = merged.get(merged.size() - 1);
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
                                if ((atBottom || isFirstLoad) && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                                    chatRepository.markAsRead(chatId, currentUserId);
                                }
                                handler.removeCallbacks(hideTypingRunnable);
                                showTypingStatus(false);
                            }
                        }
                    }

                    @Override
                    public void onError(String error) {
                        Toast.makeText(ChatActivity.this, error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void loadOlderMessages() {
        isLoadingMoreHistory = true;
        int prevItemCount = messageAdapter.getItemCount();
        chatRepository.loadMoreMessages(chatId, oldestLoadedDoc, HISTORY_PAGE_SIZE,
                new ChatRepository.PaginatedMessagesCallback() {
                    @Override
                    public void onSuccess(List<Message> olderPage, DocumentSnapshot newLastDoc) {
                        isLoadingMoreHistory = false;
                        if (isFinishing() || isDestroyed()) return;
                        if (olderPage.isEmpty() || newLastDoc == null) {
                            hasMoreHistory = false;
                            return;
                        }
                        oldestLoadedDoc = newLastDoc;
                        hasMoreHistory = olderPage.size() >= HISTORY_PAGE_SIZE;

                        historicalMessages.addAll(0, olderPage);
                        List<Message> merged = mergeMessages(historicalMessages, liveMessages);
                        messageAdapter.setMessages(merged);
                        int added = messageAdapter.getItemCount() - prevItemCount;
                        if (added > 0) {
                            rcvMessages.scrollToPosition(added);
                        }
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        isLoadingMoreHistory = false;
                    }
                });
    }

    private static List<Message> mergeMessages(List<Message> older, List<Message> recent) {
        Map<String, Message> byId = new LinkedHashMap<>();
        for (Message m : older) {
            if (m != null && m.getMessageId() != null) byId.put(m.getMessageId(), m);
        }
        for (Message m : recent) {
            if (m != null && m.getMessageId() != null) byId.put(m.getMessageId(), m);
        }
        return new ArrayList<>(byId.values());
    }

    /** Theo dõi document chat: người kia đã đọc đến đâu (✓✓) và có đang gõ không. */
    private void listenChatState() {
        chatListenerRegistration = chatRepository.listenForChat(chatId, (chat, fromCache) -> {
            if (isGroup && chat != null && chat.getParticipants() != null) {
                groupParticipantIds = new java.util.ArrayList<>(chat.getParticipants());
                return;
            }
            if (targetUserId == null) return;
            long otherReadAt = chat == null ? 0 : chat.readAtMillisOf(targetUserId);
            messageAdapter.setOtherReadAtMillis(otherReadAt);

            // Dữ liệu từ bộ nhớ đệm có thể là "typing" cũ -> bỏ qua, chờ dữ liệu từ server
            if (!fromCache) {
                handleOtherTyping(chat == null ? 0 : chat.typingAtMillisOf(targetUserId));
            }
        });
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
        if (typing && !isChatBlocked) {
            tvUserStatus.setText(R.string.chat_status_typing);
        } else {
            updateIdleStatusText();
        }

        if (messageAdapter == null) return;
        // Đang ở cuối danh sách thì cuộn theo để thấy bong bóng; đang đọc tin cũ thì không kéo đi
        boolean atBottom = !rcvMessages.canScrollVertically(1);
        messageAdapter.setTyping(typing);
        if (typing && atBottom) {
            rcvMessages.scrollToPosition(messageAdapter.getItemCount() - 1);
        }
    }

    private void updateIdleStatusText() {
        if (isChatBlocked) {
            tvUserStatus.setText(R.string.friend_profile_blocked_about);
        } else if (isGroup) {
            tvUserStatus.setText(getResources().getQuantityString(
                    R.plurals.create_group_people_count,
                    groupParticipantIds.size(), groupParticipantIds.size()));
        } else {
            tvUserStatus.setText(isPeerOnline
                    ? R.string.chat_status_online
                    : R.string.friend_profile_offline);
        }
    }

    private void checkBlockedState() {
        if (isGroup || TextUtils.isEmpty(targetUserId)) return;
        ContactRepository.getInstance().getFriendship(currentUserId, targetUserId,
                new AuthCallback<Friendship>() {
                    @Override
                    public void onSuccess(Friendship friendship) {
                        if (isFinishing() || isDestroyed()) return;
                        boolean blocked = friendship != null && Friendship.STATUS_BLOCKED.equals(friendship.getStatus());
                        applyBlockedInputState(blocked);
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                    }
                });
    }

    private void applyBlockedInputState(boolean blocked) {
        isChatBlocked = blocked;
        etMessage.setEnabled(!blocked);
        btnSend.setEnabled(!blocked);
        btnAttachment.setEnabled(!blocked);
        if (btnCamera != null) btnCamera.setEnabled(!blocked);
        if (btnMic != null) btnMic.setEnabled(!blocked);
        updateIdleStatusText();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (chatRepository != null) chatRepository.markAsRead(chatId, currentUserId);
        checkBlockedState();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopTyping(); // rời màn hình là tắt "đang gõ"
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
        if (peerListenerRegistration != null) {
            peerListenerRegistration.remove();
        }
    }

    @Override
    public void onAttachmentOption(AttachmentBottomSheet.Option option) {
        if (isChatBlocked) {
            Toast.makeText(this, R.string.friend_profile_blocked_about, Toast.LENGTH_SHORT).show();
            return;
        }
        if (mediaController != null) mediaController.onAttachmentOption(option);
    }
}
