package com.group12.chatly.ui.chat;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.ui.contacts.ContactsSelectActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Màn chọn người để bắt đầu chat 1-1, hoặc sang chọn nhiều người để tạo nhóm. */
public class NewChatActivity extends AppCompatActivity {

    private String myUid;
    private final List<NewChatPickerAdapter.Item> allUsers = new ArrayList<>();
    private String query = "";

    private NewChatPickerAdapter adapter;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_chat);

        myUid = AuthRepository.getInstance().getCurrentUserId();
        if (myUid == null) {
            finish();
            return;
        }

        RecyclerView rcvUsers = findViewById(R.id.rcv_users);
        EditText etSearch = findViewById(R.id.etSearch);
        ImageButton btnBack = findViewById(R.id.btnBack);
        tvEmpty = findViewById(R.id.tv_new_chat_empty);

        adapter = new NewChatPickerAdapter(this::openChat);
        rcvUsers.setLayoutManager(new LinearLayoutManager(this));
        rcvUsers.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());

        // Luồng: start a chat -> chọn nhiều người (contacts_select_mode)
        findViewById(R.id.btnStartGroup).setOnClickListener(v ->
                startActivity(new Intent(this, ContactsSelectActivity.class)));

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
                    long lastSeen = user.getLastSeen() != null
                            ? user.getLastSeen().toDate().getTime() : 0L;

                    allUsers.add(new NewChatPickerAdapter.Item(
                            uid, name, user.getAvatarUrl(), user.isOnline(), lastSeen));
                }
                // A-Z (không dấu) để chữ cái nhóm L, M, T... đứng đúng thứ tự
                Collections.sort(allUsers, (a, b) -> stripAccents(a.name).compareTo(stripAccents(b.name)));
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
        List<NewChatPickerAdapter.Item> out = new ArrayList<>();
        for (NewChatPickerAdapter.Item item : allUsers) {
            if (q.isEmpty() || stripAccents(item.name).contains(q)) {
                out.add(item);
            }
        }
        adapter.submit(out);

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

    private void openChat(NewChatPickerAdapter.Item item) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, item.uid);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, item.name);
        startActivity(intent);
        finish(); // quay lại sẽ về tab Chats, không phải màn chọn người
    }
}