package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ContactsSelectActivity extends AppCompatActivity {

    private final List<ContactsSelectAdapter.Item> all = new ArrayList<>();
    /** Thứ tự chọn (chip hiện theo thứ tự này). */
    private final List<ContactsSelectAdapter.Item> selectedOrder = new ArrayList<>();

    private ContactsSelectAdapter adapter;
    private EditText etSearch;
    private TextView tvCount, tvNext;
    private View btnNext, scrollChips;
    private LinearLayout layoutChips;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contacts_select);

        etSearch = findViewById(R.id.etSelectSearch);
        tvCount = findViewById(R.id.tvSelectCount);
        tvNext = findViewById(R.id.tvSelectNext);
        btnNext = findViewById(R.id.btnSelectNext);
        scrollChips = findViewById(R.id.scrollSelectedChips);
        layoutChips = findViewById(R.id.layoutSelectedChips);

        findViewById(R.id.btnSelectBack).setOnClickListener(v -> finish());

        RecyclerView rv = findViewById(R.id.rvSelectContacts);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ContactsSelectAdapter(this::toggle);
        rv.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { applyFilter(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        btnNext.setOnClickListener(v -> {
            ArrayList<String> names = new ArrayList<>();
            ArrayList<String> ids = new ArrayList<>();
            for (ContactsSelectAdapter.Item it : selectedOrder) {
                names.add(it.name);
                ids.add(it.uid);
            }
            Intent i = new Intent(this, CreateGroupActivity.class);
            i.putStringArrayListExtra(CreateGroupActivity.EXTRA_MEMBER_NAMES, names);
            i.putStringArrayListExtra(CreateGroupActivity.EXTRA_MEMBER_IDS, ids);
            startActivity(i);
        });

        setupInsets();
        loadContacts();
    }

    /** Tải người dùng thật (giống NewChatActivity), bỏ chính mình. */
    private void loadContacts() {
        final String myUid = AuthRepository.getInstance().getCurrentUserId();
        ChatRepository.getInstance().getAllUsers(new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> users) {
                all.clear();
                for (User u : users) {
                    String uid = u.getUserId();
                    if (TextUtils.isEmpty(uid) || uid.equals(myUid)) continue;

                    String name = TextUtils.isEmpty(u.getDisplayName())
                            ? getString(R.string.chats_unknown_user) : u.getDisplayName();
                    String status = getString(u.isOnline()
                            ? R.string.chat_status_online : R.string.contacts_select_offline);
                    all.add(new ContactsSelectAdapter.Item(uid, name, status, u.isOnline()));
                }
                Collections.sort(all, (x, y) -> x.name.compareToIgnoreCase(y.name));
                applyFilter();
                refreshSelection();
            }

            @Override
            public void onFailure(String errorMessage) {
                Toast.makeText(ContactsSelectActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void toggle(ContactsSelectAdapter.Item item) {
        item.selected = !item.selected;
        if (item.selected) selectedOrder.add(item);
        else selectedOrder.remove(item);
        applyFilter();
        refreshSelection();
    }

    private void applyFilter() {
        String q = etSearch.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<ContactsSelectAdapter.Item> filtered = new ArrayList<>();
        for (ContactsSelectAdapter.Item it : all) {
            if (q.isEmpty() || it.name.toLowerCase(Locale.getDefault()).contains(q)) filtered.add(it);
        }
        adapter.submit(filtered);
    }

    /** Cập nhật chip, câu đếm và nút next. */
    private void refreshSelection() {
        int n = selectedOrder.size();

        tvCount.setText(getString(R.string.contacts_select_subtitle, n));

        layoutChips.removeAllViews();
        for (ContactsSelectAdapter.Item item : selectedOrder) {
            View chip = getLayoutInflater().inflate(R.layout.item_selected_chip, layoutChips, false);
            ((TextView) chip.findViewById(R.id.tvChipName)).setText(item.name);
            chip.findViewById(R.id.btnChipRemove).setOnClickListener(v -> toggle(item));
            layoutChips.addView(chip);
        }
        scrollChips.setVisibility(n == 0 ? View.GONE : View.VISIBLE);

        tvNext.setText(n == 0
                ? getString(R.string.contacts_select_next)
                : getResources().getQuantityString(R.plurals.contacts_select_next_count, n, n));
        btnNext.setEnabled(n > 0);
        btnNext.setAlpha(n > 0 ? 1f : 0.5f);
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootContactsSelect);
        View header = findViewById(R.id.layoutSelectHeader);
        View content = findViewById(R.id.layoutSelectContent);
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