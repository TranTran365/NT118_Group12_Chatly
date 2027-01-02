package com.group12.chatly.ui.chat;

import android.Manifest;
import android.content.Context;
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
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Message;
import com.group12.chatly.data.model.Chat;

import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.multimedia.call.DemoCallBootstrap;
import com.group12.chatly.utils.PermissionHelper;

import java.util.List;
import java.util.ArrayList;
public class ChatActivity extends AppCompatActivity implements AttachmentBottomSheet.Listener {

    public static final String EXTRA_TARGET_USER_ID = "extra_target_user_id";
    public static final String EXTRA_TARGET_USER_NAME = "extra_target_user_name";
    public static final String EXTRA_GROUP_CHAT_ID = "extra_group_chat_id";
    private static final String STATE_REPLY_ID = "reply_message_id";
    private static final String STATE_PENDING_CALL = "pending_video_call";

    private static final long TYPING_THROTTLE_MS = 2500; // đang gõ: ghi tối đa 1 lần / 2,5s
    private static final long TYPING_IDLE_MS = 3000;     // ngừng gõ 3s thì tắt
    private static final long TYPING_EXPIRE_MS = 6000;   // người kia im 6s thì tự ẩn "typing…"

    private String currentUserId;
    private String targetUserId;
    private String targetUserName;
    private String chatId;
    private boolean isGroup;
    private List<String> groupParticipants = new ArrayList<>();
    private String groupSenderName;
    private String groupSenderAvatar;

    private RecyclerView rcvMessages;
    private EditText etMessage;
    private ImageButton btnSend, btnBack, btnMic;
    private ImageView btnCamera;
    private TextView tvUserName, tvUserStatus;
    private View btnScrollBottom;
    private View replyPreview;
    private TextView tvReplyPreview;
    private String replyToMessageId;
    private Boolean pendingVideoCall;
    private ActivityResultLauncher<String[]> callPermissionLauncher;
    private boolean chatReady;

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
        String groupId = getIntent().getStringExtra(EXTRA_GROUP_CHAT_ID);
        isGroup = !TextUtils.isEmpty(groupId);

        if (currentUserId == null || (!isGroup && targetUserId == null)) {
            Toast.makeText(this, "User information missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        chatId = isGroup ? groupId : ChatRepository.getDirectChatId(currentUserId, targetUserId);
        chatRepository = ChatRepository.getInstance();
        if (isGroup) {
            chatRepository.getUserById(currentUserId, new AuthCallback<com.group12.chatly.data.model.User>() {
                @Override public void onSuccess(com.group12.chatly.data.model.User user) {
                    if (isFinishing() || isDestroyed()) return;
                    groupSenderName = user.getDisplayName();
                    groupSenderAvatar = user.getAvatarUrl();
                }
                @Override public void onFailure(String error) { /* Fall back to the authentication profile. */ }
            });
        }
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_PENDING_CALL)) {
            pendingVideoCall = savedInstanceState.getBoolean(STATE_PENDING_CALL);
        }
        callPermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            Boolean video = pendingVideoCall;
            pendingVideoCall = null;
            if (video == null) return;
            if (PermissionHelper.hasAudioPermission(this) && (!video || PermissionHelper.hasCameraPermission(this))) {
                startCall(video);
            } else {
                Toast.makeText(this, R.string.chat_media_call_permission, Toast.LENGTH_LONG).show();
            }
        });

        initViews();
        setupRecyclerView();
        if (savedInstanceState != null) replyToMessageId = savedInstanceState.getString(STATE_REPLY_ID);
        getSupportFragmentManager().setFragmentResultListener(
                MessageActionsDialogFragment.REPLY_RESULT, this, (key, result) -> {
                    String id = result.getString(MessageActionsDialogFragment.REPLY_MESSAGE_ID);
                    Message original = messageAdapter.getMessageById(id);
                    if (original != null && !original.isDeleted()) {
                        replyToMessageId = id;
                        updateReplyPreview();
                        etMessage.requestFocus();
                        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) imm.showSoftInput(etMessage, InputMethodManager.SHOW_IMPLICIT);
                    }
                });
        mediaController = new ChatMediaController(this, savedInstanceState, chatId, currentUserId,
                targetUserId, messageAdapter);
        setupListeners();
        prepareConversation();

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

    private void prepareConversation() {
        setComposerEnabled(false);
        AuthCallback<Chat> callback = new AuthCallback<Chat>() {
                    @Override public void onSuccess(Chat chat) {
                        if (isFinishing() || isDestroyed()) return;
                        if (isGroup) {
                            if (!Chat.TYPE_GROUP.equals(chat.getType()) || chat.getParticipants() == null
                                    || !chat.getParticipants().contains(currentUserId)) {
                                onFailure("You are not a member of this group.");
                                return;
                            }
                            groupParticipants = new ArrayList<>(chat.getParticipants());
                            tvUserName.setText(TextUtils.isEmpty(chat.getName()) ? targetUserName : chat.getName());
                            tvUserStatus.setText(getString(R.string.group_member_count, groupParticipants.size()));
                        }
                        chatReady = true;
                        setComposerEnabled(true);
                        listenMessages();
                        if (!isGroup) listenChatState();
                        if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                            chatRepository.markAsRead(chatId, currentUserId);
                        }
                    }
                    @Override public void onFailure(String error) {
                        if (isFinishing() || isDestroyed()) return;
                        new AlertDialog.Builder(ChatActivity.this)
                                .setMessage(getString(R.string.chat_open_failed, error == null ? "" : error))
                                .setPositiveButton(R.string.chat_media_retry, (dialog, which) -> prepareConversation())
                                .setNegativeButton(R.string.cancel, (dialog, which) -> finish())
                                .setOnCancelListener(dialog -> finish()).show();
                    }
                };
        if (isGroup) chatRepository.getChatById(chatId, callback);
        else chatRepository.getOrCreateDirectChat(currentUserId, targetUserId, callback);
    }

    private void setComposerEnabled(boolean enabled) {
        etMessage.setEnabled(enabled);
        btnSend.setEnabled(enabled);
        btnMic.setEnabled(enabled);
        btnCamera.setEnabled(enabled);
        btnAttachment.setEnabled(enabled);
        findViewById(R.id.btnEmoji).setEnabled(enabled);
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
        replyPreview = findViewById(R.id.layoutReplyPreview);
        tvReplyPreview = findViewById(R.id.tvReplyPreview);

        tvUserName.setText(targetUserName != null ? targetUserName : "User");
        if (isGroup) {
            tvUserStatus.setText("");
            findViewById(R.id.btnCallVoice).setVisibility(View.GONE);
            findViewById(R.id.btnCallVideo).setVisibility(View.GONE);
        } else tvUserStatus.setText(R.string.chat_status_online);

        ImageView imgAvatar = findViewById(R.id.imgAvatar);
        if (!isGroup) chatRepository.getUserById(targetUserId, new AuthCallback<com.group12.chatly.data.model.User>() {
            @Override
            public void onSuccess(com.group12.chatly.data.model.User user) {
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
        messageAdapter = new MessageAdapter(currentUserId, isGroup);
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
        findViewById(R.id.btnCancelReply).setOnClickListener(v -> {
            replyToMessageId = null;
            updateReplyPreview();
        });

        findViewById(R.id.btnCallVoice).setOnClickListener(v -> requestCall(false));
        findViewById(R.id.btnCallVideo).setOnClickListener(v -> requestCall(true));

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

    private void requestCall(boolean video) {
        if (!ZegoCallHelper.isInitialized()) {
            DemoCallBootstrap.requestNow();
            Toast.makeText(this, R.string.chat_media_call_unavailable, Toast.LENGTH_LONG).show();
        } else if (PermissionHelper.hasAudioPermission(this) && (!video || PermissionHelper.hasCameraPermission(this))) {
            startCall(video);
        } else {
            pendingVideoCall = video;
            callPermissionLauncher.launch(video
                    ? new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA}
                    : new String[]{Manifest.permission.RECORD_AUDIO});
        }
    }

    private void startCall(boolean video) {
        boolean sent = ZegoCallHelper.startCall(this, targetUserId, targetUserName, video,
                () -> Toast.makeText(this, R.string.chat_media_call_failed, Toast.LENGTH_LONG).show());
        if (!sent) Toast.makeText(this, R.string.chat_media_call_failed, Toast.LENGTH_LONG).show();
    }

    private void sendMessageText(String text) {
        etMessage.setText(""); // ô trống -> TextWatcher tự tắt trạng thái gõ
        Message msg = Message.newText(currentUserId, "", "", text);
        String sentReplyId = replyToMessageId;
        msg.setReplyToMessageId(sentReplyId);
        replyToMessageId = null;
        updateReplyPreview();

        sendChatMessage(msg, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                // Sent successfully
            }

            @Override
            public void onFailure(String errorMessage) {
                Toast.makeText(ChatActivity.this, "Failed: " + errorMessage, Toast.LENGTH_SHORT).show();
                if (TextUtils.isEmpty(etMessage.getText())) {
                    etMessage.setText(text);
                    etMessage.setSelection(text.length());
                    if (replyToMessageId == null) replyToMessageId = sentReplyId;
                    updateReplyPreview();
                }
            }
        });
    }

    void sendChatMessage(Message message, AuthCallback<Void> callback) {
        if (!chatReady) {
            callback.onFailure(getString(R.string.chat_group_not_ready));
            return;
        }
        if (isGroup) {
            com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            String name = !TextUtils.isEmpty(groupSenderName) ? groupSenderName
                    : user == null ? null : user.getDisplayName();
            if (TextUtils.isEmpty(name)) name = currentUserId.substring(0, Math.min(8, currentUserId.length()));
            message.setSenderName(name);
            if (!TextUtils.isEmpty(groupSenderAvatar)) message.setSenderAvatar(groupSenderAvatar);
            else if (user != null && user.getPhotoUrl() != null) message.setSenderAvatar(user.getPhotoUrl().toString());
            chatRepository.sendGroupMessage(chatId, groupParticipants, message, callback);
        } else chatRepository.sendMessage(chatId, targetUserId, message, callback);
    }

    private void listenMessages() {
        messageListenerRegistration = chatRepository.listenForMessages(chatId, new ChatRepository.MessagesListener() {
            @Override
            public void onMessagesUpdated(List<Message> messages) {
                boolean atBottom = !rcvMessages.canScrollVertically(1);
                boolean isFirstLoad = messageAdapter.getItemCount() == 0;

                messageAdapter.setMessages(messages);
                updateReplyPreview();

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

    private void updateReplyPreview() {
        if (replyPreview == null || messageAdapter == null) return;
        if (TextUtils.isEmpty(replyToMessageId)) {
            replyPreview.setVisibility(View.GONE);
        } else {
            tvReplyPreview.setText(getString(R.string.chat_reply_preview,
                    messageAdapter.getReplySummary(this, replyToMessageId)));
            replyPreview.setVisibility(View.VISIBLE);
        }
    }

    /** Theo dõi document chat: người kia đã đọc đến đâu (✓✓) và có đang gõ không. */
    private void listenChatState() {
        chatListenerRegistration = chatRepository.listenForChat(chatId, (chat, fromCache) -> {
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
        if (isGroup) return;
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
        DemoCallBootstrap.requestNow();
        if (chatReady) chatRepository.markAsRead(chatId, currentUserId);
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
        if (replyToMessageId != null) outState.putString(STATE_REPLY_ID, replyToMessageId);
        if (pendingVideoCall != null) outState.putBoolean(STATE_PENDING_CALL, pendingVideoCall);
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
    }

    @Override
    public void onAttachmentOption(AttachmentBottomSheet.Option option) {
        if (mediaController != null) mediaController.onAttachmentOption(option);
    }
}
