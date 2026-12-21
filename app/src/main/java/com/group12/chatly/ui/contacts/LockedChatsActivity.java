package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.data.repository.ContactRepository;
import com.group12.chatly.ui.chat.ChatActivity;
import com.group12.chatly.ui.profile.LockPinActivity;
import com.group12.chatly.utils.ChatLockManager;
import com.group12.chatly.utils.PinManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LockedChatsActivity extends AppCompatActivity {

    private static final String STATE_VERIFIED = "state_verified";

    private final List<LockedChatsAdapter.Item> items = new ArrayList<>();
    private LockedChatsAdapter adapter;
    private TextView tvSubtitle, tvFooter;
    private RecyclerView rvLocked;
    private View layoutEmpty, root;
    private String myUid;
    private boolean verified;
    private LockedChatsAdapter.Item pendingUnlock;
    private ListenerRegistration chatsListener;

    // Vào màn hình: phải nhập PIN/vân tay
    private final ActivityResultLauncher<Intent> entryLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK) {
                    verified = true;
                    root.setVisibility(View.VISIBLE);
                    startLoading();
                } else {
                    finish();
                }
            });

    // Gỡ khoá 1 chat: nhập PIN xong mới gỡ
    private final ActivityResultLauncher<Intent> unlockLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK && pendingUnlock != null) {
                    ChatLockManager.setLocked(this, myUid, pendingUnlock.chatId, false);
                    items.remove(pendingUnlock);
                    adapter.notifyDataSetChanged();
                    bindState();
                    Toast.makeText(this, R.string.locked_chats_unlocked, Toast.LENGTH_SHORT).show();
                }
                pendingUnlock = null;
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_locked_chats);

        myUid = AuthRepository.getInstance().getCurrentUserId();
        root = findViewById(R.id.rootLockedChats);
        tvSubtitle = findViewById(R.id.tvLockedSubtitle);
        tvFooter = findViewById(R.id.tvLockedFooter);
        layoutEmpty = findViewById(R.id.layoutLockedEmpty);
        rvLocked = findViewById(R.id.rvLocked);
        findViewById(R.id.btnLockedBack).setOnClickListener(v -> finish());

        rvLocked.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LockedChatsAdapter(items, new LockedChatsAdapter.Listener() {
            @Override
            public void onUnlock(LockedChatsAdapter.Item item) {
                pendingUnlock = item;
                unlockLauncher.launch(verifyIntent());
            }

            @Override
            public void onOpen(LockedChatsAdapter.Item item) {
                Intent i = new Intent(LockedChatsActivity.this, ChatActivity.class);
                if (item.isGroup) {
                    i.putExtra(ChatActivity.EXTRA_CHAT_ID, item.chatId);
                    i.putExtra(ChatActivity.EXTRA_GROUP_NAME, item.name);
                } else {
                    i.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, item.otherUserId);
                    i.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, item.name);
                }
                startActivity(i); // ChatActivity tự hỏi PIN
            }
        });
        rvLocked.setAdapter(adapter);
        setupInsets();

        verified = savedInstanceState != null && savedInstanceState.getBoolean(STATE_VERIFIED, false);
        boolean needVerify = !verified
                && ChatLockManager.count(this, myUid) > 0
                && PinManager.getInstance(this).hasPin();
        if (needVerify) {
            root.setVisibility(View.INVISIBLE);
            entryLauncher.launch(verifyIntent());
        } else {
            verified = true;
            startLoading();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean(STATE_VERIFIED, verified);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (chatsListener != null) chatsListener.remove();
        super.onDestroy();
    }

    private Intent verifyIntent() {
        return new Intent(this, LockPinActivity.class)
                .putExtra(LockPinActivity.EXTRA_MODE, LockPinActivity.MODE_VERIFY);
    }

    // ---------- Dữ liệu ----------

    private void startLoading() {
        if (ChatLockManager.count(this, myUid) == 0 || myUid == null) {
            items.clear();
            adapter.notifyDataSetChanged();
            bindState();
            return;
        }
        chatsListener = ChatRepository.getInstance().listenRecentChats(myUid,
                new AuthCallback<List<Chat>>() {
                    @Override
                    public void onSuccess(List<Chat> chats) {
                        if (!isFinishing() && !isDestroyed()) resolve(chats);
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        Toast.makeText(LockedChatsActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** Lọc các chat đang khoá; chat 1-1 thì lấy thêm tên người kia. */
    private void resolve(List<Chat> chats) {
        Set<String> locked = ChatLockManager.getAll(this, myUid);
        List<Chat> mine = new ArrayList<>();
        List<String> otherUids = new ArrayList<>();
        for (Chat c : chats) {
            if (!locked.contains(c.getChatId())) continue;
            mine.add(c);
            if (!Chat.TYPE_GROUP.equals(c.getType())) {
                String other = otherOf(c);
                if (other != null) otherUids.add(other);
            }
        }
        if (otherUids.isEmpty()) {
            show(mine, new HashMap<>());
            return;
        }
        ContactRepository.getInstance().getUsersByIds(otherUids, new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> users) {
                Map<String, String> names = new HashMap<>();
                for (User u : users) names.put(u.getUserId(), u.getDisplayName());
                show(mine, names);
            }

            @Override
            public void onFailure(String errorMessage) {
                show(mine, new HashMap<>());
            }
        });
    }

    private String otherOf(Chat c) {
        if (c.getParticipants() == null) return null;
        for (String u : c.getParticipants()) if (!u.equals(myUid)) return u;
        return null;
    }

    private void show(List<Chat> chats, Map<String, String> names) {
        items.clear();
        for (Chat c : chats) {
            boolean group = Chat.TYPE_GROUP.equals(c.getType());
            String other = group ? null : otherOf(c);
            String name = group ? c.getName() : names.get(other);
            if (name == null || name.isEmpty()) name = "?";
            int n = c.getParticipants() == null ? 0 : c.getParticipants().size();
            String sub = group
                    ? getResources().getQuantityString(R.plurals.locked_chats_kind_group, n, n)
                    : getString(R.string.locked_chats_kind_direct);
            items.add(new LockedChatsAdapter.Item(c.getChatId(), name, sub, group, other));
        }
        adapter.notifyDataSetChanged();
        bindState();
    }

    private void bindState() {
        boolean empty = items.isEmpty();
        tvSubtitle.setText(empty ? R.string.locked_chats_subtitle_empty : R.string.locked_chats_subtitle);
        rvLocked.setVisibility(empty ? View.GONE : View.VISIBLE);
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        tvFooter.setVisibility(empty ? View.GONE : View.VISIBLE);
        tvFooter.setText(getResources().getQuantityString(
                R.plurals.locked_chats_footer, items.size(), items.size()));
    }

    private void setupInsets() {
        View header = findViewById(R.id.layoutLockedHeader);
        View content = findViewById(R.id.layoutLockedContent);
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