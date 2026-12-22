package com.group12.chatly.ui.contacts;

import android.content.Intent;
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
import java.util.Arrays;
import java.util.List;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.ContactRepository;
import com.group12.chatly.viewmodel.ContactViewModel;
import java.util.HashMap;
import java.util.Map;

public class FriendRequestsActivity extends AppCompatActivity {

    private static final boolean PREVIEW_SENT_EMPTY = true;

    private TextView tvTabReceived, tvTabSent, tvSubtitle, tvSentFooter, tvTagline;
    private View layoutEmpty, layoutSentEmpty;
    private RecyclerView rvReceived;
    private View scrollSent;
    private FriendRequestsAdapter adapter;
    private FriendRequestsSentAdapter sentAdapter;
    private final List<FriendRequestsAdapter.Item> items = new ArrayList<>();
    private final List<FriendRequestsAdapter.Item> sentItems = new ArrayList<>();

    private ContactViewModel vm;
    private boolean receivedTab = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_requests);
        vm = new ViewModelProvider(this).get(ContactViewModel.class);

        tvTagline = findViewById(R.id.tvFriendRequestsTagline);
        tvTabReceived = findViewById(R.id.tvTabReceived);
        tvTabSent = findViewById(R.id.tvTabSent);
        tvSubtitle = findViewById(R.id.tvRequestsSubtitle);
        tvSentFooter = findViewById(R.id.tvSentFooter);
        scrollSent = findViewById(R.id.scrollSent);
        layoutEmpty = findViewById(R.id.layoutRequestsEmpty);
        layoutSentEmpty = findViewById(R.id.layoutSentEmpty);

        findViewById(R.id.btnRequestsEmptyAdd).setOnClickListener(v ->
                startActivity(new Intent(this, AddFriendActivity.class)));
        findViewById(R.id.btnSentEmptyAdd).setOnClickListener(v ->
                startActivity(new Intent(this, AddFriendActivity.class)));

        rvReceived = findViewById(R.id.rvFriendRequests);
        rvReceived.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FriendRequestsAdapter(items, new FriendRequestsAdapter.Listener() {
            @Override public void onAccept(FriendRequestsAdapter.Item item, int position) {
                if (item.friendshipId != null) vm.acceptFriendRequest(item.friendshipId);
            }
            @Override public void onDecline(FriendRequestsAdapter.Item item, int position) {
                if (item.friendshipId != null) vm.removeFriendship(item.friendshipId);
            }
        });
        rvReceived.setAdapter(adapter);

        RecyclerView rvSent = findViewById(R.id.rvFriendRequestsSent);
        rvSent.setLayoutManager(new LinearLayoutManager(this));
        sentAdapter = new FriendRequestsSentAdapter(sentItems, (item, position) -> {
            if (item.uid != null) vm.cancelFriendRequest(item.uid);
        });
        rvSent.setAdapter(sentAdapter);

        findViewById(R.id.btnFriendRequestsBack).setOnClickListener(v -> finish());
        tvTabReceived.setOnClickListener(v -> selectTab(true));
        tvTabSent.setOnClickListener(v -> selectTab(false));

        setupInsets();
        observeData();
    }

    /** Dữ liệu mẫu để so giao diện với Figma. Thay bằng dữ liệu thật ở bước logic. */


    private void selectTab(boolean received) {
        receivedTab = received;
        boolean receivedEmpty = items.isEmpty();
        boolean sentEmpty = sentItems.isEmpty();
        boolean showReceivedEmpty = received && receivedEmpty;
        boolean showSentEmpty = !received && sentEmpty;

        tvTabReceived.setBackgroundResource(received ? R.drawable.bg_filter_active : android.R.color.transparent);
        tvTabSent.setBackgroundResource(received ? android.R.color.transparent : R.drawable.bg_filter_active);

        // Tagline đổi khi đang ở frame rỗng
        boolean anyEmpty = showReceivedEmpty || showSentEmpty;
        if (tvTagline != null) {
            tvTagline.setText(anyEmpty ? R.string.friend_requests_tagline_empty : R.string.friend_requests_tagline);
        }

        tvTabReceived.setText(receivedEmpty
                ? getString(R.string.friend_requests_tab_received_empty)
                : getString(R.string.friend_requests_tab_received, items.size()));

        rvReceived.setVisibility(received && !receivedEmpty ? View.VISIBLE : View.GONE);
        if (layoutEmpty != null) {
            layoutEmpty.setVisibility(showReceivedEmpty ? View.VISIBLE : View.GONE);
        }
        scrollSent.setVisibility(!received && !sentEmpty ? View.VISIBLE : View.GONE);
        if (layoutSentEmpty != null) {
            layoutSentEmpty.setVisibility(showSentEmpty ? View.VISIBLE : View.GONE);
        }

        tvSubtitle.setVisibility(anyEmpty ? View.GONE : View.VISIBLE);
        tvSubtitle.setText(received
                ? getString(R.string.friend_requests_subtitle, items.size())
                : getString(R.string.friend_requests_sent_subtitle));
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootFriendRequests);
        View header = findViewById(R.id.layoutFriendRequestsHeader);
        View content = findViewById(R.id.layoutFriendRequestsContent);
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

    private void observeData() {
        vm.getPendingRequestsState().observe(this, state -> {
            if (state.isSuccess()) resolve(state.getData(), true, items, adapter);
            else if (state.isError()) toast(state.getErrorMessage());
        });
        vm.getPendingSentState().observe(this, state -> {
            if (state.isSuccess()) resolve(state.getData(), false, sentItems, sentAdapter);
            else if (state.isError()) toast(state.getErrorMessage());
        });
        vm.getActionState().observe(this, state -> {
            if (state.isSuccess()) { vm.loadPendingRequests(); vm.loadPendingSent(); }
            else if (state.isError()) toast(state.getErrorMessage());
        });
        selectTab(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        vm.loadPendingRequests();
        vm.loadPendingSent();
    }

    /** Friendship -> Item (lấy tên người kia từ users). */
    private void resolve(List<Friendship> list, boolean received,
                         List<FriendRequestsAdapter.Item> target, RecyclerView.Adapter<?> ad) {
        List<String> ids = new ArrayList<>();
        if (list != null) {
            for (Friendship f : list) ids.add(received ? f.getRequesterId() : f.getReceiverId());
        }
        if (ids.isEmpty()) {
            target.clear();
            ad.notifyDataSetChanged();
            afterListChanged();
            return;
        }
        ContactRepository.getInstance().getUsersByIds(ids, new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> users) {
                if (isFinishing() || isDestroyed()) return;
                Map<String, String> names = new HashMap<>();
                for (User u : users) names.put(u.getUserId(), u.getDisplayName());
                target.clear();
                for (Friendship f : list) {
                    String uid = received ? f.getRequesterId() : f.getReceiverId();
                    String n = names.get(uid);
                    target.add(new FriendRequestsAdapter.Item(n == null ? "?" : n, uid, f.getFriendshipId()));
                }
                ad.notifyDataSetChanged();
                afterListChanged();
            }

            @Override
            public void onFailure(String errorMessage) { toast(errorMessage); }
        });
    }

    private void afterListChanged() {
        tvSentFooter.setText(getResources().getQuantityString(
                R.plurals.friend_requests_sent_footer, sentItems.size(), sentItems.size()));
        selectTab(receivedTab);
    }

    private void toast(String msg) {
        if (msg != null) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

}
