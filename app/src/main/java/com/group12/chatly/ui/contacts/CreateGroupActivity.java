package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.multimedia.MediaPickerHelper;
import com.group12.chatly.ui.chat.ChatActivity;
import com.group12.chatly.viewmodel.AuthState;
import com.group12.chatly.viewmodel.ChatViewModel;

import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends AppCompatActivity {

    /** ArrayList<String> tên các bạn đã chọn ở màn select (theo thứ tự chọn). */
    public static final String EXTRA_MEMBER_NAMES = "extra_member_names";
    /** ArrayList<String> UIDs các bạn đã chọn ở màn select. */
    public static final String EXTRA_MEMBER_IDS = "extra_member_ids";
    private static final int MAX_NAME = 50;

    private ChatViewModel chatViewModel;
    private final List<GroupMembersAdapter.Item> members = new ArrayList<>();
    private final List<String> memberIds = new ArrayList<>();
    private GroupMembersAdapter membersAdapter;

    private EditText etName;
    private TextView tvCounter;
    private View btnCreate, btnGroupPhoto;
    private Uri selectedAvatarUri;
    private ActivityResultLauncher<PickVisualMediaRequest> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        chatViewModel = new ViewModelProvider(this).get(ChatViewModel.class);

        etName = findViewById(R.id.etGroupName);
        tvCounter = findViewById(R.id.tvGroupNameCounter);
        btnCreate = findViewById(R.id.btnCreateGroup);
        btnGroupPhoto = findViewById(R.id.btnGroupPhoto);

        findViewById(R.id.btnCreateGroupBack).setOnClickListener(v -> finish());

        imagePickerLauncher = MediaPickerHelper.registerSingleImagePicker(this, this::onGroupAvatarSelected);
        View.OnClickListener pickPhotoClick = v -> MediaPickerHelper.launchSingleImagePicker(imagePickerLauncher);
        btnGroupPhoto.setOnClickListener(pickPhotoClick);
        findViewById(R.id.tvGroupAddPhoto).setOnClickListener(pickPhotoClick);

        bindMembers();
        loadCurrentUserInitials();

        etName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { bindName(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        bindName();

        btnCreate.setOnClickListener(v -> createGroup());

        observeViewModel();
        setupInsets();
    }

    private void onGroupAvatarSelected(Uri uri) {
        if (uri == null) return;
        selectedAvatarUri = uri;
        if (btnGroupPhoto instanceof ViewGroup && ((ViewGroup) btnGroupPhoto).getChildCount() > 1) {
            View child = ((ViewGroup) btnGroupPhoto).getChildAt(1);
            if (child instanceof ImageView) {
                ImageView iv = (ImageView) child;
                iv.setImageTintList(null);
                ViewGroup.LayoutParams lp = iv.getLayoutParams();
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                iv.setLayoutParams(lp);
                Glide.with(this).load(uri).circleCrop().into(iv);
            }
        }
    }

    private void loadCurrentUserInitials() {
        AuthRepository.getInstance().getCurrentUserProfile(new AuthCallback<User>() {
            @Override
            public void onSuccess(User user) {
                if (user == null || members.isEmpty() || isFinishing() || isDestroyed()) return;
                String initials = FriendRequestsAdapter.initialsOf(user.getDisplayName());
                members.set(0, new GroupMembersAdapter.Item(getString(R.string.create_group_you), initials));
                if (membersAdapter != null) {
                    membersAdapter.notifyItemChanged(0);
                }
            }

            @Override
            public void onFailure(String errorMessage) {
            }
        });
    }

    private void createGroup() {
        String name = etName.getText().toString().trim();
        if (name.isEmpty()) return;
        if (memberIds.isEmpty()) {
            Toast.makeText(this, R.string.contacts_select_next, Toast.LENGTH_SHORT).show();
            return;
        }
        chatViewModel.createGroupChat(name, selectedAvatarUri, memberIds);
    }

    private void observeViewModel() {
        chatViewModel.getActiveChatState().observe(this, state -> {
            if (state == null) return;
            if (state.getStatus() == AuthState.Status.LOADING) {
                btnCreate.setEnabled(false);
                btnCreate.setAlpha(0.5f);
            } else if (state.getStatus() == AuthState.Status.SUCCESS && state.getData() != null) {
                Chat groupChat = state.getData();
                Intent intent = new Intent(this, ChatActivity.class);
                intent.putExtra(ChatActivity.EXTRA_CHAT_ID, groupChat.getChatId());
                intent.putExtra(ChatActivity.EXTRA_IS_GROUP, true);
                intent.putExtra(ChatActivity.EXTRA_GROUP_NAME, groupChat.getName());
                startActivity(intent);
                setResult(RESULT_OK);
                finish();
            } else if (state.getStatus() == AuthState.Status.ERROR) {
                bindName();
                if (!TextUtils.isEmpty(state.getErrorMessage())) {
                    Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void bindMembers() {
        members.clear();
        memberIds.clear();

        members.add(new GroupMembersAdapter.Item(getString(R.string.create_group_you), "ME"));

        List<String> ids = getIntent().getStringArrayListExtra(EXTRA_MEMBER_IDS);
        if (ids != null) {
            memberIds.addAll(ids);
        }

        List<String> names = getIntent().getStringArrayListExtra(EXTRA_MEMBER_NAMES);
        if (names != null) {
            for (String n : names) {
                members.add(new GroupMembersAdapter.Item(n, FriendRequestsAdapter.initialsOf(n)));
            }
        }

        RecyclerView rv = findViewById(R.id.rvGroupMembers);
        rv.setLayoutManager(new GridLayoutManager(this, 3));
        membersAdapter = new GroupMembersAdapter(members);
        rv.setAdapter(membersAdapter);

        ((TextView) findViewById(R.id.tvGroupPeopleCount)).setText(
                getResources().getQuantityString(R.plurals.create_group_people_count,
                        members.size(), members.size()));
    }

    /** Cập nhật bộ đếm ký tự và trạng thái nút create. */
    private void bindName() {
        int len = etName.getText().length();
        tvCounter.setText(getString(R.string.create_group_name_counter, len, MAX_NAME));
        boolean ok = !etName.getText().toString().trim().isEmpty();
        btnCreate.setEnabled(ok);
        btnCreate.setAlpha(ok ? 1f : 0.5f);
    }

    private void setupInsets() {
        View root = findViewById(R.id.rootCreateGroup);
        View header = findViewById(R.id.layoutCreateGroupHeader);
        View content = findViewById(R.id.layoutCreateGroupContent);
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