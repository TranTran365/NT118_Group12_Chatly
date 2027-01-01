package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.SwitchCompat;
import com.group12.chatly.ui.profile.LockPinActivity;
import com.group12.chatly.utils.ChatLockManager;
import com.group12.chatly.utils.ChatMuteManager;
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
import java.util.HashSet;
import java.util.Set;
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
    private String myName = "?";
    private String memberState;
    private List<String> participants = new ArrayList<>();
    private List<GroupInfoMembersAdapter.Item> currentItems = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private TextView btnRemove;

    private SwitchCompat swLock;

    private final androidx.activity.result.ActivityResultLauncher<androidx.activity.result.PickVisualMediaRequest> photoPicker =
            com.group12.chatly.multimedia.MediaPickerHelper.registerSingleImagePicker(this, this::changePhoto);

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
        findViewById(R.id.btnGroupInfoMore).setOnClickListener(v -> showMore());
        findViewById(R.id.btnGroupCall).setOnClickListener(v -> comingSoon());   // TODO Zego group call
        findViewById(R.id.btnGroupVideo).setOnClickListener(v -> comingSoon());  // TODO Zego group video
        findViewById(R.id.btnGroupMedia).setOnClickListener(v -> startActivity(
                new Intent(this, com.group12.chatly.ui.chat.ChatMediaGalleryActivity.class)
                        .putExtra("extra_chat_id", chatId)));
        findViewById(R.id.btnGroupAdd).setOnClickListener(v -> pickMembersToAdd());
        btnRemove = findViewById(R.id.btnGroupRemove);
        btnRemove.setOnClickListener(v -> confirmRemove());
        if (myUid != null) {
            ContactRepository.getInstance().getUsersByIds(Collections.singletonList(myUid),
                    new AuthCallback<List<User>>() {
                        @Override
                        public void onSuccess(List<User> users) {
                            if (!users.isEmpty() && users.get(0).getDisplayName() != null) {
                                myName = users.get(0).getDisplayName();
                            }
                        }

                        @Override
                        public void onFailure(String errorMessage) { }
                    });
        }

        SwitchCompat swNotify = findViewById(R.id.swGroupNotifications);
        swNotify.setChecked(!ChatMuteManager.isMuted(this, myUid, chatId));
        swNotify.setOnCheckedChangeListener((b, checked) ->
                ChatMuteManager.setMuted(this, myUid, chatId, !checked));
        findViewById(R.id.btnGroupLeave).setOnClickListener(v -> confirmLeave());

        if (chatId == null) {
            bindHeader("hội cà phê");
            bindMembers(previewMembers(), true);
        } else {
            chatListener = ChatRepository.getInstance().listenForChat(chatId, (chat, fromCache) -> {
                if (leaving) return;
                // Bị xoá khỏi nhóm (hoặc mất quyền đọc) -> đóng màn
                if (chat == null || !chat.getParticipants().contains(myUid)) {
                    if (!fromCache) finish();
                    return;
                }

                if (chat.getAvatarUrl() != null && !chat.getAvatarUrl().isEmpty()) {
                    TextView avatar = findViewById(R.id.tvGroupInfoInitials);
                    com.bumptech.glide.Glide.with(this).load(chat.getAvatarUrl()).circleCrop()
                            .into(new com.bumptech.glide.request.target.CustomTarget<android.graphics.drawable.Drawable>() {
                                @Override public void onResourceReady(@androidx.annotation.NonNull android.graphics.drawable.Drawable d,
                                                                      com.bumptech.glide.request.transition.Transition<? super android.graphics.drawable.Drawable> t) {
                                    avatar.setBackground(d);
                                    avatar.setTextColor(android.graphics.Color.TRANSPARENT);
                                }
                                @Override public void onLoadCleared(android.graphics.drawable.Drawable d) { }
                            });
                }

                groupName = chat.getName() == null ? "" : chat.getName();

                // Bỏ qua cập nhật typing/unread để không mất lựa chọn đang tick
                String state = chat.getName() + chat.getParticipants() + chat.getAdminIds();
                if (state.equals(memberState)) return;
                memberState = state;
                participants = new ArrayList<>(chat.getParticipants());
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

    private void showMore() {
        String[] options = {"Rename group", "Change photo"};
        new AlertDialog.Builder(this).setItems(options, (d, which) -> {
            if (which == 0) {
                renameGroup();
            } else {
                photoPicker.launch(new androidx.activity.result.PickVisualMediaRequest.Builder()
                        .setMediaType(androidx.activity.result.contract.ActivityResultContracts
                                .PickVisualMedia.ImageOnly.INSTANCE).build());
            }
        }).show();
    }

    private void renameGroup() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine();
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(50)});
        input.setText(groupName);
        new AlertDialog.Builder(this)
                .setTitle("Rename group")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty() && !name.equals(groupName)) {
                        ChatRepository.getInstance().updateGroupName(chatId, name, toastOnError());
                    }
                })
                .show();
    }

    private void changePhoto(android.net.Uri uri) {
        if (chatId == null) return;
        toast("Uploading photo...");
        com.group12.chatly.data.repository.StorageRepository.getInstance().uploadChatMedia(
                chatId, uri, "avatar", "group_" + System.currentTimeMillis() + ".jpg",
                new com.group12.chatly.data.repository.StorageCallback<String>() {
                    @Override public void onProgress(int p) { }
                    @Override public void onSuccess(String url) {
                        ChatRepository.getInstance().updateGroupAvatar(chatId, url, toastOnError());
                    }
                    @Override public void onFailure(String e) { toast(e); }
                });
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
        currentItems = members;
        selected.clear();
        btnRemove.setVisibility(View.GONE);
        rvMembers.setAdapter(new GroupInfoMembersAdapter(members, viewerIsAdmin, uids -> {
            selected.clear();
            selected.addAll(uids);
            btnRemove.setVisibility(uids.isEmpty() ? View.GONE : View.VISIBLE);
        }));
        findViewById(R.id.btnGroupAdd).setVisibility(viewerIsAdmin ? View.VISIBLE : View.GONE);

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
        ChatRepository.getInstance().removeGroupMembers(chatId, myUid,
                Collections.singletonList(myUid),
                getString(R.string.group_system_left, myName), new AuthCallback<Void>() {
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

    private void confirmRemove() {
        List<String> ids = new ArrayList<>(selected);
        if (chatId == null || ids.isEmpty()) return;
        List<String> names = new ArrayList<>();
        for (GroupInfoMembersAdapter.Item item : currentItems) {
            if (ids.contains(item.uid)) names.add(item.name);
        }
        String joined = TextUtils.join(", ", names);
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.group_remove_confirm, joined))
                .setNegativeButton(R.string.group_info_cancel, null)
                .setPositiveButton(R.string.group_remove, (d, w) ->
                        ChatRepository.getInstance().removeGroupMembers(chatId, myUid, ids,
                                getString(R.string.group_system_removed, myName, joined), toastOnError()))
                .show();
    }

    /** Chọn trong số bạn bè chưa ở trong nhóm. */
    private void pickMembersToAdd() {
        if (chatId == null) return;
        ContactRepository repo = ContactRepository.getInstance();
        List<String> ids = new ArrayList<>();
        // Đọc 1 lần cả 2 chiều của quan hệ bạn bè
        repo.getFriendIds(myUid, new AuthCallback<List<String>>() {
            @Override
            public void onSuccess(List<String> friendIds) {
                for (String id : friendIds) {
                    if (!participants.contains(id)) ids.add(id);
                }
                repo.getUsersByIds(ids, new AuthCallback<List<User>>() {
                    @Override
                    public void onSuccess(List<User> users) {
                        if (!isFinishing() && !isDestroyed()) showAddDialog(users);
                    }

                    @Override
                    public void onFailure(String errorMessage) { toast(errorMessage); }
                });
            }

            @Override
            public void onFailure(String errorMessage) { toast(errorMessage); }
        });
    }

    private void showAddDialog(List<User> users) {
        if (users.isEmpty()) {
            toast(getString(R.string.group_add_no_friends));
            return;
        }
        String[] names = new String[users.size()];
        boolean[] checked = new boolean[users.size()];
        for (int i = 0; i < names.length; i++) {
            String n = users.get(i).getDisplayName();
            names[i] = n == null ? "?" : n;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.group_info_action_add)
                .setMultiChoiceItems(names, checked, (d, which, on) -> checked[which] = on)
                .setNegativeButton(R.string.group_info_cancel, null)
                .setPositiveButton(R.string.group_add, (d, w) -> {
                    List<String> newIds = new ArrayList<>();
                    List<String> newNames = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) {
                        if (!checked[i]) continue;
                        newIds.add(users.get(i).getUserId());
                        newNames.add(names[i]);
                    }
                    if (newIds.isEmpty()) return;
                    ChatRepository.getInstance().addGroupMembers(chatId, myUid, newIds,
                            getString(R.string.group_system_added, myName, TextUtils.join(", ", newNames)),
                            toastOnError());
                })
                .show();
    }

    private AuthCallback<Void> toastOnError() {
        return new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) { }

            @Override
            public void onFailure(String errorMessage) { toast(errorMessage); }
        };
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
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