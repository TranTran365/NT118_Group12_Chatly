package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ContactsSelectActivity extends AppCompatActivity {

    // true = mở sẵn 2 người đã chọn như frame Figma; false = bắt đầu trống (đúng luồng thật)
    private static final boolean PREVIEW_PRESELECT = false;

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
            for (ContactsSelectAdapter.Item it : selectedOrder) names.add(it.name);
            Intent i = new Intent(this, CreateGroupActivity.class);
            i.putStringArrayListExtra(CreateGroupActivity.EXTRA_MEMBER_NAMES, names);
            startActivity(i);
        });

        setupInsets();
        showPreview();
    }

    /** Dữ liệu mẫu để so với Figma. Thay bằng danh sách bạn bè thật ở bước logic. */
    private void showPreview() {
        all.clear();
        all.add(new ContactsSelectAdapter.Item("Linh Trần", "online", true));
        all.add(new ContactsSelectAdapter.Item("Minh Anh", "online · ready to yap", true));
        all.add(new ContactsSelectAdapter.Item("Tuấn Nguyễn", "last seen 12 minutes ago", false));
        Collections.sort(all, (a, b) -> a.name.compareToIgnoreCase(b.name));

        if (PREVIEW_PRESELECT) {
            toggle(all.get(1));
            toggle(all.get(0));
        } else {
            applyFilter();
            refreshSelection();
        }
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