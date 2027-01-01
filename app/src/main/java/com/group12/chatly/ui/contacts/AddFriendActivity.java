package com.group12.chatly.ui.contacts;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.group12.chatly.R;

import java.util.Locale;

import android.view.inputmethod.EditorInfo;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;
import com.group12.chatly.ui.chat.ChatActivity;
import com.group12.chatly.viewmodel.ContactViewModel;
import java.util.List;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.ChatRepository;

public class AddFriendActivity extends AppCompatActivity {

    /** Các trạng thái của khối kết quả (khớp các frame Figma). */
    private enum ResultState { LOADING, FOUND, ALREADY_FRIEND, SELF, NOT_FOUND }

    // TODO: bỏ khi làm logic tìm người. Đổi giá trị để xem từng frame trên máy.
    private ContactViewModel vm;
    private User target;          // người vừa tìm thấy
    private boolean searching;    // chỉ phản ứng khi người dùng tự bấm tìm

    private TextView tvTabEmail, tvTabPhone, tvFieldLabel, tvHelper;
    private TextInputLayout tilAddFriend;
    private TextInputEditText etAddFriend;

    private View layoutResult, layoutEmpty, layoutLoading, layoutSkeleton;
    private ObjectAnimator skeletonPulse;
    private TextView tvAvatar, tvName, tvResultEmail, tvFound, tvSendLabel;
    private View btnSend, tvSelfTitle, tvSelfNote, tvSelfButton;

    private ResultState resultState = ResultState.FOUND;

    private final ActivityResultLauncher<Intent> qrLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK && r.getData() != null) {
                    showScannedUser(r.getData().getStringExtra(QrFriendActivity.EXTRA_USER_ID));
                }
            });

    private void showScannedUser(String uid) {
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (uid == null || me == null) return;
        target = null;
        searching = false;
        if (uid.equals(me.getUid())) {
            String email = me.getEmail() == null ? "" : me.getEmail();
            bindResult(me.getDisplayName() == null ? email : me.getDisplayName(), email, ResultState.SELF);
            return;
        }
        showLoading();
        ChatRepository.getInstance().getUserById(uid, new AuthCallback<User>() {
            @Override
            public void onSuccess(User u) {
                target = u;
                vm.checkFriendshipStatus(uid);
            }

            @Override
            public void onFailure(String error) {
                showNotFound();
            }
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_friend);

        tvTabEmail = findViewById(R.id.tvAddFriendTabEmail);
        tvTabPhone = findViewById(R.id.tvAddFriendTabPhone);
        tvFieldLabel = findViewById(R.id.tvAddFriendFieldLabel);
        tvHelper = findViewById(R.id.tvAddFriendHelper);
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
        tvSelfTitle = findViewById(R.id.tvAddFriendSelfTitle);
        tvSelfNote = findViewById(R.id.tvAddFriendSelfNote);
        tvSelfButton = findViewById(R.id.tvAddFriendSelfButton);

        setupInsets();
        setupClicks();
        vm = new ViewModelProvider(this).get(ContactViewModel.class);
        setupSearch();
        observeSearch();
        layoutResult.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutLoading.setVisibility(View.GONE);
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

    private void setupClicks() {
        findViewById(R.id.btnAddFriendBack).setOnClickListener(v -> finish());
        tvTabEmail.setOnClickListener(v -> selectTab(true));
        tvTabPhone.setOnClickListener(v -> selectTab(false));


        btnSend.setOnClickListener(v -> {
            if (target == null) return;
            if (resultState == ResultState.ALREADY_FRIEND) {
                Intent i = new Intent(this, ChatActivity.class);
                i.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, target.getUserId());
                i.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, target.getDisplayName());
                startActivity(i);
            } else if (resultState == ResultState.FOUND) {
                vm.sendFriendRequest(target.getUserId());
            }
        });

        findViewById(R.id.btnAddFriendInvite).setOnClickListener(v -> inviteFriends());

        findViewById(R.id.btnAddFriendQr).setOnClickListener(v ->
                qrLauncher.launch(new Intent(this, QrFriendActivity.class)));
    }

    /** Mời bạn bè qua app chia sẻ của máy, cùng nội dung với nút ở màn rỗng của Contacts. */
    private void inviteFriends() {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, getString(R.string.contacts_invite_text));
        startActivity(Intent.createChooser(share, getString(R.string.contacts_empty_btn_invite)));
    }

    /** Dữ liệu mẫu để so giao diện với Figma. Thay bằng kết quả tìm thật ở bước logic. */


    // ---------------------------------------------------------------- UI

    /** Đổi giữa tab email và phone: nền tab, nhãn, icon, kiểu bàn phím, dòng phụ. */
    private void selectTab(boolean email) {
        tvTabEmail.setBackgroundResource(email ? R.drawable.bg_filter_active : android.R.color.transparent);
        tvTabPhone.setBackgroundResource(email ? android.R.color.transparent : R.drawable.bg_filter_active);

        tvFieldLabel.setText(email ? R.string.add_friend_label_email : R.string.add_friend_label_phone);
        tvHelper.setText(email ? R.string.add_friend_helper_email : R.string.add_friend_helper_phone);
        etAddFriend.setHint(email ? R.string.add_friend_hint_email : R.string.add_friend_hint_phone);
        tilAddFriend.setStartIconDrawable(email ? R.drawable.ic_reg_mail : R.drawable.ic_prof_phone);
        etAddFriend.setInputType(email
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                : InputType.TYPE_CLASS_PHONE);
        etAddFriend.setText("");
        etAddFriend.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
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
        if (skeletonPulse != null) skeletonPulse.cancel();
        super.onDestroy();
    }

    /** Hiện kết quả tìm được (FOUND / ALREADY_FRIEND / SELF). */
    private void bindResult(String name, String email, ResultState state) {
        btnSend.setEnabled(true);
        btnSend.setAlpha(1f);
        resultState = state;
        hideLoading();
        layoutResult.setVisibility(View.VISIBLE);
        layoutEmpty.setVisibility(View.GONE);

        boolean self = state == ResultState.SELF;

        tvAvatar.setText(initialsOf(name));
        tvName.setText(name);
        tvResultEmail.setText(email);

        tvFound.setVisibility(self ? View.GONE : View.VISIBLE);
        btnSend.setVisibility(self ? View.GONE : View.VISIBLE);
        if (!self) {
            boolean friend = state == ResultState.ALREADY_FRIEND;
            tvFound.setText(friend ? R.string.add_friend_already : R.string.add_friend_found);
            tvSendLabel.setText(friend ? R.string.add_friend_message : R.string.add_friend_send);
        }

        int selfVisibility = self ? View.VISIBLE : View.GONE;
        tvSelfTitle.setVisibility(selfVisibility);
        tvSelfNote.setVisibility(selfVisibility);
        tvSelfButton.setVisibility(selfVisibility);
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

    private void setupSearch() {
        etAddFriend.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        etAddFriend.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                performSearch();
                return true;
            }
            return false;
        });
    }

    private void performSearch() {
        String q = etAddFriend.getText() == null ? "" : etAddFriend.getText().toString().trim();
        if (q.isEmpty()) return;
        target = null;

        // Tìm chính mình: repo loại sẵn uid của mình khỏi kết quả nên phải check riêng
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me != null && me.getEmail() != null && q.equalsIgnoreCase(me.getEmail())) {
            searching = false;
            String name = me.getDisplayName() == null ? q : me.getDisplayName();
            bindResult(name, me.getEmail(), ResultState.SELF);
            return;
        }
        searching = true;
        showLoading();
        vm.searchUsers(q);
    }

    private void observeSearch() {
        vm.getSearchResultState().observe(this, state -> {
            if (!searching || state.isLoading()) return;
            if (state.isError()) {
                searching = false;
                showNotFound();
                if (state.getErrorMessage() != null)
                    Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
                return;
            }
            if (state.isSuccess()) {
                List<User> r = state.getData();
                if (r == null || r.isEmpty()) { searching = false; showNotFound(); return; }
                target = r.get(0);
                vm.checkFriendshipStatus(target.getUserId()); // quyết định FOUND / ALREADY_FRIEND / đã gửi
            }
        });

        vm.getFriendshipStatusState().observe(this, state -> {
            if (target == null || !state.isSuccess()) return;
            searching = false;
            Friendship f = state.getData();
            String name = target.getDisplayName() == null ? "?" : target.getDisplayName();
            String email = target.getEmail() == null ? "" : target.getEmail();
            String myUid = FirebaseAuth.getInstance().getUid();

            if (f == null) {
                bindResult(name, email, ResultState.FOUND);
            } else if (Friendship.STATUS_ACCEPTED.equals(f.getStatus())) {
                bindResult(name, email, ResultState.ALREADY_FRIEND);
            } else if (Friendship.STATUS_PENDING.equals(f.getStatus())) {
                bindResult(name, email, ResultState.FOUND);
                if (myUid != null && myUid.equals(f.getRequesterId())) {
                    tvSendLabel.setText(R.string.add_friend_request_sent); // mình đã gửi rồi
                    btnSend.setEnabled(false);
                    btnSend.setAlpha(0.6f);
                } // người kia đã gửi cho mình: bấm Send là tự chấp nhận
            } else {
                showNotFound(); // BLOCKED: không lộ ra là đã bị chặn
            }
        });

        vm.getSendRequestState().observe(this, state -> {
            if (state.isLoading()) {
                btnSend.setEnabled(false);
                btnSend.setAlpha(0.6f);
            } else if (state.isError()) {
                btnSend.setEnabled(true);
                btnSend.setAlpha(1f);
                if (state.getErrorMessage() != null)
                    Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
