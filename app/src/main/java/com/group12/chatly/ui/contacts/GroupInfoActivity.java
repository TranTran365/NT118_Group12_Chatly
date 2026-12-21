package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import android.content.Intent; // đã có
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.SwitchCompat;
import com.group12.chatly.ui.profile.LockPinActivity;
import com.group12.chatly.utils.ChatLockManager;
import com.group12.chatly.utils.PinManager;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.MainActivity;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.data.repository.ContactRepository;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Màn group info. Chạy không có EXTRA_CHAT_ID thì hiện data preview giống Figma. */
public class GroupInfoActivity extends AppCompatActivity {

    public static final String EXTRA_CHAT_ID = "extra_chat_id";

    private String chatId;
    private String myUid;
    private String groupName = "";
    private RecyclerView rvMembers;
    private ListenerRegistration chatListener;
    private boolean leaving;

    private SwitchCompat swLock;
    private boolean updatingLockUi = false;

    // Bật: chưa có PIN thì đặt PIN (màn cũ của App lock), đặt xong mới khoá
    private final ActivityResultLauncher<Intent> lockEnableLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK) ChatLockManager.setLocked(this, myUid, chatId, true);
                refreshLockSwitch();
            });

    // Tắt: phải nhập đúng PIN
    private final ActivityResultLauncher<Intent> lockDisableLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() == RESULT_OK) ChatLockManager.setLocked(this, myUid, chatId, false);
                refreshLockSwitch();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_info);

        chatId = getIntent().getStringExtra(EXTRA_CHAT_ID);
        myUid = AuthRepository.getInstance().getCurrentUserId();
        rvMembers = findViewById(R.id.rvGroupMembers);

        swLock = findViewById(R.id.swGroupLock);
        refreshLockSwitch();
        swLock.setOnCheckedChangeListener((b, checked) -> {
            if (updatingLockUi || chatId == null) return; // chế độ preview: không lưu
            if (checked) {
                if (PinManager.getInstance(this).hasPin()) {
                    ChatLockManager.setLocked(this, myUid, chatId, true);
                } else {
                    lockEnableLauncher.launch(pinIntent(LockPinActivity.MODE_CREATE));
                }
            } else {
                lockDisableLauncher.launch(pinIntent(LockPinActivity.MODE_VERIFY));
            }
        });

        findViewById(R.id.btnGroupInfoBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnGroupInfoMore).setOnClickListener(v -> comingSoon());
        findViewById(R.id.btnGroupCall).setOnClickListener(v -> comingSoon());   // TODO Zego group call
        findViewById(R.id.btnGroupVideo).setOnClickListener(v -> comingSoon());  // TODO Zego group video
        findViewById(R.id.btnGroupMedia).setOnClickListener(v -> comingSoon());  // TODO màn media
        findViewById(R.id.btnGroupAdd).setOnClickListener(v -> comingSoon());    // TODO addGroupMembers
        findViewById(R.id.btnGroupLeave).setOnClickListener(v -> confirmLeave());
        // TODO: lưu swGroupNotifications / swGroupLock theo chat

        if (chatId == null) {
            bindHeader("hội cà phê");
            bindMembers(previewMembers(), true);
        } else {
            chatListener = ChatRepository.getInstance().listenForChat(chatId, (chat, fromCache) -> {
                if (chat == null || leaving) return;
                loadMembers(chat);
            });
        }
        setupInsets();
    }

    private void refreshLockSwitch() {
        updatingLockUi = true;
        swLock.setChecked(chatId != null && ChatLockManager.isLocked(this, myUid, chatId));
        updatingLockUi = false;
    }

    private Intent pinIntent(int mode) {
        return new Intent(this, LockPinActivity.class).putExtra(LockPinActivity.EXTRA_MODE, mode);
    }

    @Override
    protected void onDestroy() {
        if (chatListener != null) chatListener.remove();
        super.onDestroy();
    }

    private void loadMembers(Chat chat) {
        groupName = chat.getName() == null ? "" : chat.getName();
        bindHeader(groupName);
        List<String> admins = chat.getAdminIds();
        boolean viewerIsAdmin = admins != null && admins.contains(myUid);

        ContactRepository.getInstance().getUsersByIds(chat.getParticipants(),
                new AuthCallback<List<User>>() {
                    @Override
                    public void onSuccess(List<User> users) {
                        bindMembers(toItems(users, admins), viewerIsAdmin);
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        Toast.makeText(GroupInfoActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** Thứ tự: mình trước, rồi admin, rồi theo tên. */
    private List<GroupInfoMembersAdapter.Item> toItems(List<User> users, List<String> admins) {
        List<GroupInfoMembersAdapter.Item> l = new ArrayList<>();
        SimpleDateFormat fmt = new SimpleDateFormat("H:mm", Locale.getDefault());
        for (User u : users) {
            String uid = u.getUserId();
            boolean me = uid != null && uid.equals(myUid);
            boolean admin = admins != null && admins.contains(uid);
            boolean creator = admin && !admins.isEmpty() && admins.get(0).equals(uid);
            String status;
            if (me) {
                status = getString(creator ? R.string.group_info_you_created : R.string.group_info_you);
            } else if (u.isOnline()) {
                status = getString(R.string.group_info_online);
            } else if (u.getLastSeen() != null) {
                status = getString(R.string.group_info_last_seen, fmt.format(u.getLastSeen().toDate()));
            } else {
                status = "";
            }
            String name = u.getDisplayName() == null ? "?" : u.getDisplayName();
            l.add(new GroupInfoMembersAdapter.Item(uid, name, status, !me && u.isOnline(), admin));
        }
        Collections.sort(l, (a, b) -> {
            boolean am = a.uid != null && a.uid.equals(myUid), bm = b.uid != null && b.uid.equals(myUid);
            if (am != bm) return am ? -1 : 1;
            if (a.admin != b.admin) return a.admin ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        });
        return l;
    }

    private void bindHeader(String name) {
        groupName = name;
        ((TextView) findViewById(R.id.tvGroupInfoInitials)).setText(FriendRequestsAdapter.initialsOf(name));
        ((TextView) findViewById(R.id.tvGroupInfoName)).setText(name);
    }

    private void bindMembers(List<GroupInfoMembersAdapter.Item> members, boolean viewerIsAdmin) {
        rvMembers.setAdapter(new GroupInfoMembersAdapter(members, viewerIsAdmin, null));
        int n = members.size();
        ((TextView) findViewById(R.id.tvGroupInfoSubtitle)).setText(
                getResources().getQuantityString(R.plurals.group_info_subtitle_people, n, n));
        ((TextView) findViewById(R.id.tvGroupInfoMemberCount)).setText(
                getResources().getQuantityString(R.plurals.group_info_member_count, n, n));
    }

    private List<GroupInfoMembersAdapter.Item> previewMembers() {
        List<GroupInfoMembersAdapter.Item> l = new ArrayList<>();
        l.add(new GroupInfoMembersAdapter.Item("u1", "Alex Morgan", getString(R.string.group_info_you_created), false, true));
        l.add(new GroupInfoMembersAdapter.Item("u2", "Minh Anh", getString(R.string.group_info_online), true, false));
        l.add(new GroupInfoMembersAdapter.Item("u3", "Tuấn Nguyễn", getString(R.string.group_info_last_seen, "9:10"), false, false));
        l.add(new GroupInfoMembersAdapter.Item("u4", "Linh Trần", getString(R.string.group_info_online), true, false));
        return l;
    }

    private void confirmLeave() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.group_info_leave_title)
                .setMessage(getString(R.string.group_info_leave_message, groupName))
                .setNegativeButton(R.string.group_info_cancel, null)
                .setPositiveButton(R.string.group_info_leave_confirm, (d, w) -> leaveGroup())
                .show();
    }

    private void leaveGroup() {
        if (chatId == null || myUid == null) { finish(); return; } // preview
        leaving = true;
        ChatRepository.getInstance().removeGroupMember(chatId, myUid, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void r) {
                Intent main = new Intent(GroupInfoActivity.this, MainActivity.class);
                main.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(main);
                finish();
            }

            @Override
            public void onFailure(String errorMessage) {
                leaving = false;
                Toast.makeText(GroupInfoActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });

        ChatLockManager.setLocked(GroupInfoActivity.this, myUid, chatId, false);
    }

    private void comingSoon() {
        Toast.makeText(this, R.string.group_info_coming_soon, Toast.LENGTH_SHORT).show();
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootGroupInfo);
        View header = findViewById(R.id.layoutGroupInfoHeader);
        View content = findViewById(R.id.layoutGroupInfoContent);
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