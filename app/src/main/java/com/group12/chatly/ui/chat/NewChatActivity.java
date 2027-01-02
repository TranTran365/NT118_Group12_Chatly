package com.group12.chatly.ui.chat;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.data.repository.ContactRepository;
import com.group12.chatly.ui.chats.ChatAdapter;
import com.group12.chatly.ui.chats.ChatItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Màn chọn người để bắt đầu một cuộc trò chuyện 1-1. */
public class NewChatActivity extends AppCompatActivity {

    public static final String EXTRA_FIND_FRIENDS = "extra_find_friends";

    private String myUid;
    private final List<ChatItem> allUsers = new ArrayList<>();
    private String query = "";

    private ChatAdapter adapter;
    private TextView tvEmpty;
    private boolean findFriends;
    private boolean creatingGroup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_chat);
        findFriends = getIntent().getBooleanExtra(EXTRA_FIND_FRIENDS, false);
        if (findFriends) ((TextView) findViewById(R.id.tvNewChatTitle)).setText(R.string.find_friends_title);

        myUid = AuthRepository.getInstance().getCurrentUserId();
        if (myUid == null) {
            finish();
            return;
        }

        RecyclerView rcvUsers = findViewById(R.id.rcv_users);
        EditText etSearch = findViewById(R.id.etSearch);
        ImageButton btnBack = findViewById(R.id.btnBack);
        tvEmpty = findViewById(R.id.tv_new_chat_empty);
        View createGroup = findViewById(R.id.btnCreateGroup);
        createGroup.setVisibility(findFriends ? View.GONE : View.VISIBLE);
        createGroup.setOnClickListener(v -> showGroupMembers());

        adapter = new ChatAdapter(this::openChat);
        rcvUsers.setLayoutManager(new LinearLayoutManager(this));
        rcvUsers.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString();
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        loadUsers();
    }

    private void loadUsers() {
        ChatRepository.getInstance().getAllUsers(new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> users) {
                allUsers.clear();
                for (User user : users) {
                    String uid = user.getUserId();
                    if (TextUtils.isEmpty(uid) || uid.equals(myUid)) continue; // bỏ chính mình

                    String name = TextUtils.isEmpty(user.getDisplayName())
                            ? getString(R.string.chats_unknown_user) : user.getDisplayName();
                    // Dòng phụ: ưu tiên bio, không có thì hiện email
                    String sub = !TextUtils.isEmpty(user.getBio()) ? user.getBio() : user.getEmail();

                    allUsers.add(new ChatItem(
                            ChatRepository.getDirectChatId(myUid, uid), uid, name,
                            user.getAvatarUrl(), sub == null ? "" : sub, 0, 0, false));
                }
                applyFilter();
            }

            @Override
            public void onFailure(String errorMessage) {
                Toast.makeText(NewChatActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyFilter() {
        String q = stripAccents(query.trim());
        List<ChatItem> out = new ArrayList<>();
        for (ChatItem item : allUsers) {
            if (q.isEmpty() || stripAccents(item.name).contains(q)) {
                out.add(item);
            }
        }
        adapter.submitList(out);

        if (out.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            if (!allUsers.isEmpty() && !q.isEmpty()) {
                tvEmpty.setText(R.string.new_chat_no_match);
            } else {
                tvEmpty.setText(R.string.new_chat_empty);
            }
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
    }

    private static String stripAccents(String s) {
        if (s == null) return "";
        String normalized = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        String plain = normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return plain.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.getDefault());
    }

    private void openChat(ChatItem item) {
        if (findFriends) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage(getString(R.string.friend_request_confirm, item.name))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.friend_request_send, (dialog, which) -> sendFriendRequest(item))
                    .show();
            return;
        }
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, item.otherUserId);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, item.name);
        startActivity(intent);
        finish(); // quay lại sẽ về tab Chats, không phải màn chọn người
    }

    private void sendFriendRequest(ChatItem item) {
        ContactRepository.getInstance().sendFriendRequest(myUid, item.otherUserId, new AuthCallback<Friendship>() {
            @Override public void onSuccess(Friendship result) {
                if (isFinishing() || isDestroyed()) return;
                int message = Friendship.STATUS_ACCEPTED.equals(result.getStatus())
                        ? R.string.friend_request_accepted : R.string.friend_request_sent;
                Toast.makeText(NewChatActivity.this, message, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override public void onFailure(String error) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(NewChatActivity.this, error, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void showGroupMembers() {
        if (creatingGroup) return;
        if (allUsers.size() < 2) {
            Toast.makeText(this, R.string.group_members_required, Toast.LENGTH_SHORT).show();
            return;
        }
        List<ChatItem> candidates = new ArrayList<>(allUsers);
        String[] names = new String[candidates.size()];
        boolean[] selected = new boolean[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) names[i] = candidates.get(i).name;
        new MaterialAlertDialogBuilder(this).setTitle(R.string.group_choose_members)
                .setMultiChoiceItems(names, selected, (dialog, which, checked) -> selected[which] = checked)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.group_create, (dialog, which) -> {
                    List<String> members = new ArrayList<>();
                    for (int i = 0; i < selected.length; i++) {
                        if (selected[i]) members.add(candidates.get(i).otherUserId);
                    }
                    if (members.size() < 2 || members.size() > 29) {
                        Toast.makeText(this, R.string.group_members_required, Toast.LENGTH_LONG).show();
                        return;
                    }
                    showGroupName(members);
                }).show();
    }

    private void showGroupName(List<String> members) {
        EditText nameInput = new EditText(this);
        nameInput.setHint(R.string.group_name_hint);
        nameInput.setSingleLine(true);
        nameInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.group_name_title).setView(nameInput)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.group_create, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        nameInput.setError(getString(R.string.group_name_required));
                        return;
                    }
                    dialog.dismiss();
                    creatingGroup = true;
                    findViewById(R.id.btnCreateGroup).setEnabled(false);
                    ChatRepository.getInstance().createGroupChat(myUid, name, null, members, new AuthCallback<Chat>() {
                        @Override public void onSuccess(Chat chat) {
                            if (isFinishing() || isDestroyed()) return;
                            Intent intent = new Intent(NewChatActivity.this, ChatActivity.class);
                            intent.putExtra(ChatActivity.EXTRA_GROUP_CHAT_ID, chat.getChatId());
                            intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, chat.getName());
                            startActivity(intent);
                            finish();
                        }
                        @Override public void onFailure(String error) {
                            if (isFinishing() || isDestroyed()) return;
                            creatingGroup = false;
                            findViewById(R.id.btnCreateGroup).setEnabled(true);
                            Toast.makeText(NewChatActivity.this, error, Toast.LENGTH_LONG).show();
                        }
                    });
                }));
        dialog.show();
    }
}
