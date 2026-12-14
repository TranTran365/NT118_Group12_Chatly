package com.group12.chatly.ui.contacts;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.ui.chat.ChatActivity;
import com.group12.chatly.viewmodel.AuthState;
import com.group12.chatly.viewmodel.ContactViewModel;

import java.util.List;
import java.util.Locale;

public class AddFriendActivity extends AppCompatActivity {

    /** Các trạng thái của khối kết quả (khớp các frame Figma). */
    private enum ResultState { IDLE, LOADING, FOUND, PENDING_SENT, ALREADY_FRIEND, SELF, NOT_FOUND }

    private ContactViewModel contactViewModel;
    private User currentUser;
    private User matchedUser;
    private boolean isEmailTab = true;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable;

    private TextView tvTabEmail, tvTabPhone, tvFieldLabel, tvHelper;
    private View layoutCountryCode;
    private TextInputLayout tilAddFriend;
    private TextInputEditText etAddFriend;

    private View layoutResult, layoutEmpty, layoutLoading, layoutSkeleton;
    private ObjectAnimator skeletonPulse;
    private TextView tvAvatar, tvName, tvResultEmail, tvFound, tvSendLabel;
    private View btnSend, btnCancel, ivStatusCheck, tvSelfTitle, tvSelfNote, tvSelfButton;

    private ResultState resultState = ResultState.IDLE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_friend);

        contactViewModel = new ViewModelProvider(this).get(ContactViewModel.class);

        tvTabEmail = findViewById(R.id.tvAddFriendTabEmail);
        tvTabPhone = findViewById(R.id.tvAddFriendTabPhone);
        tvFieldLabel = findViewById(R.id.tvAddFriendFieldLabel);
        tvHelper = findViewById(R.id.tvAddFriendHelper);
        layoutCountryCode = findViewById(R.id.layoutCountryCode);
        tilAddFriend = findViewById(R.id.tilAddFriend);
        etAddFriend = findViewById(R.id.etAddFriend);

        layoutResult = findViewById(R.id.layoutAddFriendResult);
        layoutEmpty = findViewById(R.id.layoutAddFriendEmpty);
        layoutLoading = findViewById(R.id.layoutAddFriendLoading);
        layoutSkeleton = findViewById(R.id.layoutAddFriendSkeleton);

        tvAvatar = findViewById(R.id.tvAddFriendAvatar);
        tvName = findViewById(R.id.tvAddFriendName);
        tvResultEmail = findViewById(R.id.tvAddFriendResultEmail);
        tvFound = findViewById(R.id.tvAddFriendFound);
        tvSendLabel = findViewById(R.id.tvAddFriendSendLabel);
        btnSend = findViewById(R.id.btnAddFriendSend);
        btnCancel = findViewById(R.id.btnAddFriendCancel);
        ivStatusCheck = findViewById(R.id.ivAddFriendStatusCheck);
        tvSelfTitle = findViewById(R.id.tvAddFriendSelfTitle);
        tvSelfNote = findViewById(R.id.tvAddFriendSelfNote);
        tvSelfButton = findViewById(R.id.tvAddFriendSelfButton);

        setupInsets();
        setupClicks();
        setupSearchInput();
        observeViewModel();
        loadCurrentUser();
        clearResultViews();
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootAddFriend);
        View header = findViewById(R.id.layoutAddFriendHeader);
        View content = findViewById(R.id.layoutAddFriendContent);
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

    private void loadCurrentUser() {
        AuthRepository.getInstance().getCurrentUserProfile(new AuthCallback<User>() {
            @Override
            public void onSuccess(User result) {
                currentUser = result;
            }

            @Override
            public void onFailure(String errorMessage) {
            }
        });
    }

    private void setupSearchInput() {
        etAddFriend.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (pendingSearchRunnable != null) searchHandler.removeCallbacks(pendingSearchRunnable);
                performSearch();
                return true;
            }
            return false;
        });

        etAddFriend.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                if (pendingSearchRunnable != null) {
                    searchHandler.removeCallbacks(pendingSearchRunnable);
                }
                String raw = s != null ? s.toString().trim() : "";
                if (raw.length() < 3) {
                    clearResultViews();
                    return;
                }
                pendingSearchRunnable = AddFriendActivity.this::performSearch;
                searchHandler.postDelayed(pendingSearchRunnable, 450);
            }
        });
    }

    private void performSearch() {
        String raw = etAddFriend.getText() != null ? etAddFriend.getText().toString().trim() : "";
        if (raw.isEmpty()) {
            clearResultViews();
            return;
        }

        if (currentUser != null && isSelfQuery(raw)) {
            matchedUser = currentUser;
            String contactInfo = isEmailTab ? nz(currentUser.getEmail()) : nz(currentUser.getPhoneNumber());
            bindResult(nz(currentUser.getDisplayName()), contactInfo, ResultState.SELF);
            return;
        }

        matchedUser = null;
        showLoading();
        contactViewModel.searchUsers(raw);
    }

    private boolean isSelfQuery(String rawQuery) {
        if (currentUser == null) return false;
        if (isEmailTab) {
            return !TextUtils.isEmpty(currentUser.getEmail())
                    && rawQuery.equalsIgnoreCase(currentUser.getEmail().trim());
        } else {
            String myDigits = nz(currentUser.getPhoneNumber()).replaceAll("\\D", "");
            String queryDigits = rawQuery.replaceAll("\\D", "");
            return !myDigits.isEmpty() && !queryDigits.isEmpty()
                    && (myDigits.equals(queryDigits) || myDigits.endsWith(queryDigits));
        }
    }

    private void observeViewModel() {
        contactViewModel.getSearchResultState().observe(this, state -> {
            if (state == null || state.getStatus() == AuthState.Status.IDLE) return;
            if (state.getStatus() == AuthState.Status.LOADING) {
                showLoading();
                return;
            }
            if (state.getStatus() == AuthState.Status.ERROR) {
                showNotFound();
                return;
            }

            List<User> results = state.getData();
            if (results == null || results.isEmpty()) {
                showNotFound();
                return;
            }

            String rawQuery = etAddFriend.getText() != null ? etAddFriend.getText().toString().trim() : "";
            matchedUser = pickBestMatch(results, rawQuery);
            if (matchedUser == null || TextUtils.isEmpty(matchedUser.getUserId())) {
                showNotFound();
                return;
            }

            contactViewModel.checkFriendshipStatus(matchedUser.getUserId());
        });

        contactViewModel.getFriendshipStatusState().observe(this, state -> {
            if (state == null || matchedUser == null) return;
            if (state.getStatus() == AuthState.Status.LOADING) return;
            if (state.getStatus() == AuthState.Status.ERROR) {
                bindFoundUser(ResultState.FOUND);
                return;
            }

            Friendship friendship = state.getData();
            String myUid = AuthRepository.getInstance().getCurrentUserId();
            if (friendship == null) {
                bindFoundUser(ResultState.FOUND);
            } else if (Friendship.STATUS_BLOCKED.equals(friendship.getStatus())) {
                showNotFound();
            } else if (Friendship.STATUS_ACCEPTED.equals(friendship.getStatus())) {
                bindFoundUser(ResultState.ALREADY_FRIEND);
            } else if (Friendship.STATUS_PENDING.equals(friendship.getStatus())
                    && myUid != null && myUid.equals(friendship.getRequesterId())) {
                bindFoundUser(ResultState.PENDING_SENT);
            } else {
                bindFoundUser(ResultState.FOUND);
            }
        });

        contactViewModel.getSendRequestState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.SUCCESS && state.getData() != null) {
                if (Friendship.STATUS_ACCEPTED.equals(state.getData().getStatus())) {
                    Toast.makeText(this, R.string.add_friend_now_friends, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, R.string.add_friend_sent, Toast.LENGTH_SHORT).show();
                }
            } else if (state.getStatus() == AuthState.Status.ERROR && !TextUtils.isEmpty(state.getErrorMessage())) {
                Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        contactViewModel.getActionState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.SUCCESS) {
                Toast.makeText(this, R.string.add_friend_request_cancelled, Toast.LENGTH_SHORT).show();
                contactViewModel.resetActionState();
            } else if (state.getStatus() == AuthState.Status.ERROR && !TextUtils.isEmpty(state.getErrorMessage())) {
                Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
                contactViewModel.resetActionState();
            }
        });
    }

    private User pickBestMatch(List<User> results, String rawQuery) {
        String lower = rawQuery.toLowerCase(Locale.getDefault());
        String digits = rawQuery.replaceAll("\\D", "");
        for (User u : results) {
            if (isEmailTab && u.getEmail() != null && u.getEmail().trim().equalsIgnoreCase(lower)) {
                return u;
            }
            if (!isEmailTab && !digits.isEmpty() && u.getPhoneNumber() != null) {
                String uDigits = u.getPhoneNumber().replaceAll("\\D", "");
                if (uDigits.equals(digits) || uDigits.endsWith(digits)) {
                    return u;
                }
            }
        }
        return results.get(0);
    }

    private void bindFoundUser(ResultState state) {
        if (matchedUser == null) return;
        String name = !TextUtils.isEmpty(matchedUser.getDisplayName())
                ? matchedUser.getDisplayName()
                : getString(R.string.chats_unknown_user);
        String subtitle = isEmailTab
                ? nz(matchedUser.getEmail())
                : (!TextUtils.isEmpty(matchedUser.getPhoneNumber()) ? matchedUser.getPhoneNumber() : nz(matchedUser.getEmail()));
        bindResult(name, subtitle, state);
    }

    private void setupClicks() {
        findViewById(R.id.btnAddFriendBack).setOnClickListener(v -> finish());
        tvTabEmail.setOnClickListener(v -> selectTab(true));
        tvTabPhone.setOnClickListener(v -> selectTab(false));

        btnSend.setOnClickListener(v -> {
            if (matchedUser == null || TextUtils.isEmpty(matchedUser.getUserId())) return;
            if (resultState == ResultState.ALREADY_FRIEND) {
                Intent intent = new Intent(this, ChatActivity.class);
                intent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, matchedUser.getUserId());
                intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, matchedUser.getDisplayName());
                startActivity(intent);
                finish();
            } else if (resultState == ResultState.FOUND) {
                contactViewModel.sendFriendRequest(matchedUser.getUserId());
            }
        });

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> {
                if (matchedUser != null && !TextUtils.isEmpty(matchedUser.getUserId())) {
                    contactViewModel.cancelFriendRequest(matchedUser.getUserId());
                }
            });
        }

        findViewById(R.id.btnAddFriendInvite).setOnClickListener(v -> inviteFriends());
    }

    /** Mời bạn bè qua app chia sẻ của máy, cùng nội dung với nút ở màn rỗng của Contacts. */
    private void inviteFriends() {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, getString(R.string.contacts_invite_text));
        startActivity(Intent.createChooser(share, getString(R.string.contacts_empty_btn_invite)));
    }

    private void clearResultViews() {
        resultState = ResultState.IDLE;
        hideLoading();
        layoutResult.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
    }

    // ---------------------------------------------------------------- UI

    /** Đổi giữa tab email và phone: nền tab, nhãn, icon, kiểu bàn phím, dòng phụ. */
    private void selectTab(boolean email) {
        isEmailTab = email;
        tvTabEmail.setBackgroundResource(email ? R.drawable.bg_filter_active : android.R.color.transparent);
        tvTabPhone.setBackgroundResource(email ? android.R.color.transparent : R.drawable.bg_filter_active);
        if (layoutCountryCode != null) {
            layoutCountryCode.setVisibility(email ? View.GONE : View.VISIBLE);
        }

        tvFieldLabel.setText(email ? R.string.add_friend_label_email : R.string.add_friend_label_phone);
        tvHelper.setText(email ? R.string.add_friend_helper_email : R.string.add_friend_helper_phone);
        etAddFriend.setHint(email ? R.string.add_friend_hint_email : R.string.add_friend_hint_phone);
        tilAddFriend.setStartIconDrawable(email ? R.drawable.ic_reg_mail : R.drawable.ic_prof_phone);
        etAddFriend.setInputType(email
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                : InputType.TYPE_CLASS_PHONE);
        etAddFriend.setText("");
        clearResultViews();
    }

    private void showLoading() {
        resultState = ResultState.LOADING;
        layoutResult.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutLoading.setVisibility(View.VISIBLE);

        if (skeletonPulse == null) {
            skeletonPulse = ObjectAnimator.ofFloat(layoutSkeleton, View.ALPHA, 1f, 0.45f);
            skeletonPulse.setDuration(800);
            skeletonPulse.setRepeatMode(ObjectAnimator.REVERSE);
            skeletonPulse.setRepeatCount(ObjectAnimator.INFINITE);
            skeletonPulse.setInterpolator(new LinearInterpolator());
        }
        if (!skeletonPulse.isStarted()) skeletonPulse.start();
    }

    private void hideLoading() {
        if (skeletonPulse != null) skeletonPulse.cancel();
        layoutSkeleton.setAlpha(1f);
        layoutLoading.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (pendingSearchRunnable != null) searchHandler.removeCallbacks(pendingSearchRunnable);
        if (skeletonPulse != null) skeletonPulse.cancel();
        super.onDestroy();
    }

    /** Hiện kết quả tìm được (FOUND / PENDING_SENT / ALREADY_FRIEND / SELF). */
    private void bindResult(String name, String subtitle, ResultState state) {
        resultState = state;
        hideLoading();
        layoutResult.setVisibility(View.VISIBLE);
        layoutEmpty.setVisibility(View.GONE);

        boolean self = state == ResultState.SELF;
        boolean pendingSent = state == ResultState.PENDING_SENT;
        boolean friend = state == ResultState.ALREADY_FRIEND;

        tvAvatar.setText(initialsOf(name));
        tvName.setText(name);
        tvResultEmail.setText(subtitle);

        tvFound.setVisibility(self ? View.GONE : View.VISIBLE);
        if (ivStatusCheck != null) {
            ivStatusCheck.setVisibility((friend || pendingSent) ? View.VISIBLE : View.GONE);
        }
        btnSend.setVisibility((self || pendingSent) ? View.GONE : View.VISIBLE);
        if (btnCancel != null) {
            btnCancel.setVisibility(pendingSent ? View.VISIBLE : View.GONE);
        }

        if (!self) {
            if (friend) {
                tvFound.setText(R.string.add_friend_already);
                tvSendLabel.setText(R.string.add_friend_message);
            } else if (pendingSent) {
                tvFound.setText(R.string.add_friend_requested_status);
            } else {
                tvFound.setText(R.string.add_friend_found);
                tvSendLabel.setText(R.string.add_friend_send);
            }
        }

        int selfVisibility = self ? View.VISIBLE : View.GONE;
        tvSelfTitle.setVisibility(selfVisibility);
        tvSelfNote.setVisibility(selfVisibility);
        tvSelfButton.setVisibility(selfVisibility);
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    /** Không tìm thấy ai: ẩn khối kết quả, hiện khối "no one here just yet". */
    private void showNotFound() {
        resultState = ResultState.NOT_FOUND;
        hideLoading();
        layoutResult.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
    }

    private static String initialsOf(String name) {
        if (name == null || name.trim().isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.getDefault());
    }
}
