package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.R;
import com.group12.chatly.viewmodel.AuthState;
import com.group12.chatly.viewmodel.ContactViewModel;

import java.util.ArrayList;
import java.util.List;

public class FriendRequestsActivity extends AppCompatActivity {

    private ContactViewModel contactViewModel;
    private TextView tvTabReceived, tvTabSent, tvSubtitle, tvSentFooter, tvTagline;
    private View layoutEmpty, layoutSentEmpty;
    private RecyclerView rvReceived;
    private View scrollSent;
    private FriendRequestsAdapter adapter;
    private FriendRequestsSentAdapter sentAdapter;
    private final List<FriendRequestsAdapter.Item> items = new ArrayList<>();
    private final List<FriendRequestsAdapter.Item> sentItems = new ArrayList<>();
    private boolean currentTabReceived = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_requests);

        contactViewModel = new ViewModelProvider(this).get(ContactViewModel.class);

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
                if (!TextUtils.isEmpty(item.friendshipId)) {
                    contactViewModel.acceptFriendRequest(item.friendshipId);
                }
            }
            @Override public void onDecline(FriendRequestsAdapter.Item item, int position) {
                if (!TextUtils.isEmpty(item.friendshipId)) {
                    contactViewModel.removeFriendship(item.friendshipId);
                }
            }
        });
        rvReceived.setAdapter(adapter);

        RecyclerView rvSent = findViewById(R.id.rvFriendRequestsSent);
        rvSent.setLayoutManager(new LinearLayoutManager(this));
        sentAdapter = new FriendRequestsSentAdapter(sentItems, (item, position) -> {
            if (!TextUtils.isEmpty(item.friendshipId)) {
                contactViewModel.removeFriendship(item.friendshipId);
            }
        });
        rvSent.setAdapter(sentAdapter);

        findViewById(R.id.btnFriendRequestsBack).setOnClickListener(v -> finish());
        tvTabReceived.setOnClickListener(v -> selectTab(true));
        tvTabSent.setOnClickListener(v -> selectTab(false));

        setupInsets();
        observeViewModel();
        selectTab(true);
    }

    @Override
    protected void onStart() {
        super.onStart();
        contactViewModel.startListeningToFriendRequests();
    }

    @Override
    protected void onStop() {
        super.onStop();
        contactViewModel.stopFriendRequestsListeners();
    }

    private void observeViewModel() {
        contactViewModel.getReceivedRequestDetailsState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.SUCCESS) {
                items.clear();
                List<ContactViewModel.FriendRequestDetail> list = state.getData();
                if (list != null) {
                    for (ContactViewModel.FriendRequestDetail detail : list) {
                        String name = !TextUtils.isEmpty(detail.user.getDisplayName())
                                ? detail.user.getDisplayName()
                                : getString(R.string.chats_unknown_user);
                        items.add(new FriendRequestsAdapter.Item(
                                detail.user.getUserId(),
                                detail.friendship.getFriendshipId(),
                                name));
                    }
                }
                adapter.notifyDataSetChanged();
                selectTab(currentTabReceived);
            } else if (state.getStatus() == AuthState.Status.ERROR && !TextUtils.isEmpty(state.getErrorMessage())) {
                Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        contactViewModel.getSentRequestDetailsState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.SUCCESS) {
                sentItems.clear();
                List<ContactViewModel.FriendRequestDetail> list = state.getData();
                if (list != null) {
                    for (ContactViewModel.FriendRequestDetail detail : list) {
                        String name = !TextUtils.isEmpty(detail.user.getDisplayName())
                                ? detail.user.getDisplayName()
                                : getString(R.string.chats_unknown_user);
                        sentItems.add(new FriendRequestsAdapter.Item(
                                detail.user.getUserId(),
                                detail.friendship.getFriendshipId(),
                                name));
                    }
                }
                sentAdapter.notifyDataSetChanged();
                tvSentFooter.setText(getResources().getQuantityString(
                        R.plurals.friend_requests_sent_footer, sentItems.size(), sentItems.size()));
                selectTab(currentTabReceived);
            } else if (state.getStatus() == AuthState.Status.ERROR && !TextUtils.isEmpty(state.getErrorMessage())) {
                Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        contactViewModel.getActionState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.ERROR && !TextUtils.isEmpty(state.getErrorMessage())) {
                Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
                contactViewModel.resetActionState();
            } else if (state.getStatus() == AuthState.Status.SUCCESS) {
                contactViewModel.resetActionState();
            }
        });
    }

    private void selectTab(boolean received) {
        currentTabReceived = received;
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
}
