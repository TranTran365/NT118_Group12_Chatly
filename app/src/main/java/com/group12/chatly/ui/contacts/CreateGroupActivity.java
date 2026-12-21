package com.group12.chatly.ui.contacts;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.group12.chatly.MainActivity;
import com.group12.chatly.R;
import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.ui.chat.ChatActivity;

import java.util.ArrayList;
import java.util.List;

public class CreateGroupActivity extends AppCompatActivity {

    /** ArrayList<String> tên các bạn đã chọn ở màn select (theo thứ tự chọn). */
    public static final String EXTRA_MEMBER_NAMES = "extra_member_names";
    /** ArrayList<String> uid các bạn đã chọn, cùng thứ tự với EXTRA_MEMBER_NAMES. */
    public static final String EXTRA_MEMBER_IDS = "extra_member_ids";
    private static final int MAX_NAME = 50;

    private final List<GroupMembersAdapter.Item> members = new ArrayList<>();
    private EditText etName;
    private TextView tvCounter;
    private View btnCreate;
    private final ArrayList<String> memberIds = new ArrayList<>();
    private boolean creating;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        etName = findViewById(R.id.etGroupName);
        tvCounter = findViewById(R.id.tvGroupNameCounter);
        btnCreate = findViewById(R.id.btnCreateGroup);

        findViewById(R.id.btnCreateGroupBack).setOnClickListener(v -> finish());

        // TODO (bước logic): mở bộ chọn ảnh (MediaPickerHelper) cho ảnh nhóm
        findViewById(R.id.btnGroupPhoto).setOnClickListener(v -> { });
        findViewById(R.id.tvGroupAddPhoto).setOnClickListener(v -> { });

        bindMembers();

        etName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { bindName(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        bindName(); // trạng thái ban đầu: bộ đếm 0 và nút create bị khóa

        btnCreate.setOnClickListener(v -> createGroup());

        setupInsets();
    }

    private void bindMembers() {
        members.clear();
        // "you" luôn đứng đầu
        String you = getString(R.string.create_group_you);
        members.add(new GroupMembersAdapter.Item(you, FriendRequestsAdapter.initialsOf(you)));

        List<String> names = getIntent().getStringArrayListExtra(EXTRA_MEMBER_NAMES);
        if (names == null) names = new ArrayList<>();

        ArrayList<String> ids = getIntent().getStringArrayListExtra(EXTRA_MEMBER_IDS);
        memberIds.clear();
        if (ids != null) memberIds.addAll(ids);
        for (String n : names) {
            members.add(new GroupMembersAdapter.Item(n, FriendRequestsAdapter.initialsOf(n)));
        }

        RecyclerView rv = findViewById(R.id.rvGroupMembers);
        rv.setLayoutManager(new GridLayoutManager(this, 3));
        rv.setAdapter(new GroupMembersAdapter(members));

        ((TextView) findViewById(R.id.tvGroupPeopleCount)).setText(
                getResources().getQuantityString(R.plurals.create_group_people_count,
                        members.size(), members.size()));
    }

    /** Cập nhật bộ đếm ký tự và trạng thái nút create. */
    private void bindName() {
        int len = etName.getText().length();
        tvCounter.setText(getString(R.string.create_group_name_counter, len, MAX_NAME));
        boolean ok = !creating && !etName.getText().toString().trim().isEmpty();
        btnCreate.setEnabled(ok);
        btnCreate.setAlpha(ok ? 1f : 0.5f);
    }

    /** Tạo nhóm trên Firestore rồi mở chat nhóm (ảnh nhóm: chưa làm, để trống). */
    private void createGroup() {
        String myUid = AuthRepository.getInstance().getCurrentUserId();
        String name = etName.getText().toString().trim();
        if (creating || myUid == null || name.isEmpty() || memberIds.isEmpty()) return;

        creating = true;
        bindName();
        ChatRepository.getInstance().createGroupChat(myUid, name, null, memberIds,
                new AuthCallback<Chat>() {
                    @Override
                    public void onSuccess(Chat chat) {
                        openGroupChat(chat);
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        creating = false;
                        bindName();
                        Toast.makeText(CreateGroupActivity.this,
                                getString(R.string.create_group_failed, errorMessage),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    /** Về tab Chats (xóa các màn chọn người) rồi mở chat nhóm ở trên cùng. */
    private void openGroupChat(Chat chat) {
        Intent main = new Intent(this, MainActivity.class);
        main.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        Intent chatIntent = new Intent(this, ChatActivity.class);
        chatIntent.putExtra(ChatActivity.EXTRA_CHAT_ID, chat.getChatId());
        chatIntent.putExtra(ChatActivity.EXTRA_GROUP_NAME, chat.getName());

        startActivities(new Intent[]{main, chatIntent});
        finish();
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