package com.group12.chatly.ui.contacts;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;

import java.util.ArrayList;
import java.util.List;

public class BlockedPeopleActivity extends AppCompatActivity {

    private TextView tvFooter;
    private BlockedPeopleAdapter adapter;
    private final List<FriendRequestsAdapter.Item> items = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_blocked_people);

        tvFooter = findViewById(R.id.tvBlockedFooter);
        findViewById(R.id.btnBlockedBack).setOnClickListener(v -> finish());

        RecyclerView rv = findViewById(R.id.rvBlocked);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BlockedPeopleAdapter(items, (item, position) -> {
            // TODO (bước logic): gọi unblock rồi cập nhật danh sách
        });
        rv.setAdapter(adapter);

        setupInsets();
        showPreview();
    }

    /** Dữ liệu mẫu để so với Figma. Thay bằng dữ liệu thật ở bước logic. */
    private void showPreview() {
        items.clear();
        items.add(new FriendRequestsAdapter.Item("Quân Lê"));
        adapter.notifyDataSetChanged();
        bindFooter();
    }

    private void bindFooter() {
        tvFooter.setText(getResources().getQuantityString(
                R.plurals.blocked_people_footer, items.size(), items.size()));
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootBlockedPeople);
        View header = findViewById(R.id.layoutBlockedHeader);
        View content = findViewById(R.id.layoutBlockedContent);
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