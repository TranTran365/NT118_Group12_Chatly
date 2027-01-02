package com.group12.chatly.ui.contacts;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.group12.chatly.data.repository.ContactRepository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.group12.chatly.R;
import com.group12.chatly.data.model.Contact;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.multimedia.call.DemoCallBootstrap;
import com.group12.chatly.ui.chat.ChatActivity;
import com.group12.chatly.ui.chat.NewChatActivity;
import com.group12.chatly.viewmodel.ContactViewModel;
import com.group12.chatly.utils.PermissionHelper;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

public class ContactsFragment extends Fragment implements ContactActionsDialogFragment.Listener {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_ONLINE = 1;
    public static final int FILTER_REQUESTS = 2;

    private TextView tvAlphabetIndex;
    private View[] filterTabs;
    private int selectedFilter = FILTER_ALL;

    private RecyclerView rcvContacts;
    private RecyclerView rcvContactsOnline;
    private EditText etContactsSearch;

    private View layoutContactsEmpty, layoutContactsFilters, frameContactsList, btnAddFriend;
    private TextView tvContactsTagline;

    private ContactsAdapter contactsAdapter;
    private ContactsOnlineAdapter onlineAdapter;
    private ContactViewModel contactViewModel;
    private ListenerRegistration pendingRequestsListener;
    private final List<Friendship> pendingRequests = new ArrayList<>();
    private Contact pendingCallContact;
    private boolean pendingCallVideo;
    private ActivityResultLauncher<String[]> callPermissionLauncher;

    private final List<Contact> allContacts = new ArrayList<>();
    private final List<Contact> onlineContactsList = new ArrayList<>();

    public ContactsFragment() {
        super(R.layout.fragment_contacts);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            pendingCallContact = (Contact) savedInstanceState.getSerializable("pending_call_contact");
            pendingCallVideo = savedInstanceState.getBoolean("pending_call_video");
        }
        callPermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            Contact contact = pendingCallContact;
            boolean video = pendingCallVideo;
            pendingCallContact = null;
            if (contact == null || !isAdded()) return;
            if (PermissionHelper.hasAudioPermission(requireContext())
                    && (!video || PermissionHelper.hasCameraPermission(requireContext()))) {
                placeZegoCall(contact, video);
            } else {
                Toast.makeText(requireContext(), R.string.chat_media_call_permission, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingCallContact != null) {
            outState.putSerializable("pending_call_contact", pendingCallContact);
            outState.putBoolean("pending_call_video", pendingCallVideo);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvAlphabetIndex = view.findViewById(R.id.tvAlphabetIndex);
        rcvContacts = view.findViewById(R.id.rcvContacts);
        rcvContactsOnline = view.findViewById(R.id.rcvContactsOnline);
        etContactsSearch = view.findViewById(R.id.etContactsSearch);

        layoutContactsEmpty = view.findViewById(R.id.layoutContactsEmpty);
        layoutContactsFilters = view.findViewById(R.id.layoutContactsFilters);
        frameContactsList = view.findViewById(R.id.frameContactsList);
        btnAddFriend = view.findViewById(R.id.btnAddFriend);
        tvContactsTagline = view.findViewById(R.id.tvContactsTagline);

        view.findViewById(R.id.btnEmptyAddFriend).setOnClickListener(v -> showFriendMenu());
        btnAddFriend.setOnClickListener(v -> showFriendMenu());
        view.findViewById(R.id.btnEmptyInvite).setOnClickListener(v -> inviteFriends());

        // Ẩn các banner chưa có nguồn dữ liệu thật (Requests)
        View layoutRequestsBanner = view.findViewById(R.id.layoutRequestsBanner);
        if (layoutRequestsBanner != null) layoutRequestsBanner.setVisibility(View.GONE);
        if (layoutRequestsBanner != null) layoutRequestsBanner.setOnClickListener(v -> showPendingRequests());

        View tvRequestsBadge = view.findViewById(R.id.tvContactsRequestsBadge);
        if (tvRequestsBadge != null) tvRequestsBadge.setVisibility(View.GONE);

        View layoutFilterRequests = view.findViewById(R.id.layoutContactsFilterRequests);
        if (layoutFilterRequests != null) layoutFilterRequests.setVisibility(View.GONE);

        setupAdapters();
        setupFilterTabs(view);
        setupSearch();

        observeFriendships();
        selectFilter(selectedFilter);
    }

    private void setupAdapters() {
        // Contacts list adapter
        contactsAdapter = new ContactsAdapter();
        contactsAdapter.setOnContactActionListener(new ContactsAdapter.OnContactActionListener() {
            @Override
            public void onContactMessageClick(Contact contact) {
                openChat(contact);
            }

            @Override
            public void onContactVoiceClick(Contact contact) {
                startZegoCall(contact, false);
            }

            @Override
            public void onContactVideoClick(Contact contact) {
                startZegoCall(contact, true);
            }

            @Override
            public void onContactLongClick(Contact contact) {
                ContactActionsDialogFragment.newInstance(contact)
                        .show(getChildFragmentManager(), ContactActionsDialogFragment.TAG);
            }
        });

        if (rcvContacts != null) {
            rcvContacts.setLayoutManager(new LinearLayoutManager(requireContext()));
            rcvContacts.setAdapter(contactsAdapter);

            if (rcvContacts.getItemAnimator() instanceof SimpleItemAnimator) {
                ((SimpleItemAnimator) rcvContacts.getItemAnimator()).setSupportsChangeAnimations(false);
            }
        }

        // Online contacts adapter
        onlineAdapter = new ContactsOnlineAdapter();
        onlineAdapter.setOnOnlineContactClickListener(this::openChat);

        if (rcvContactsOnline != null) {
            rcvContactsOnline.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
            rcvContactsOnline.setAdapter(onlineAdapter);
        }
    }

    @Override
    public void onContactAction(Contact contact, ContactActionsDialogFragment.Action action) {
        if (contact == null) return;
        switch (action) {
            case MESSAGE:
                openChat(contact);
                break;
            case CALL:
                startZegoCall(contact, false);
                break;
            case PROFILE:
                ContactProfileBottomSheet.newInstance(contact)
                        .show(getChildFragmentManager(), ContactProfileBottomSheet.TAG);
                break;
            case BLOCK:
                confirm("Block " + contact.getDisplayName() + "?",
                        "They won't be able to message or call you.",
                        () -> {
                            // TODO: chờ Backend thêm blockUser()
                            Toast.makeText(requireContext(), "Coming soon", Toast.LENGTH_SHORT).show();
                        });
                break;
            case REMOVE:
                confirm("Remove " + contact.getDisplayName() + "?",
                        "You will no longer be friends.",
                        () -> removeContact(contact));
                break;
        }
    }

    private void confirm(String title, String message, Runnable onConfirm) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", (d, w) -> onConfirm.run())
                .show();
    }

    private void removeContact(Contact contact) {
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me == null || TextUtils.isEmpty(contact.getUserId())) return;

        String friendshipId = ContactRepository.getCompositeFriendshipId(me.getUid(), contact.getUserId());
        ContactRepository.getInstance().removeFriendship(friendshipId, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (isAdded()) Toast.makeText(requireContext(), R.string.friend_removed, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(String errorMessage) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void startZegoCall(Contact contact, boolean isVideo) {
        if (contact == null || TextUtils.isEmpty(contact.getUserId()) || getContext() == null) return;
        if (!ZegoCallHelper.isInitialized()) {
            DemoCallBootstrap.requestNow();
            Toast.makeText(requireContext(), R.string.chat_media_call_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        if (PermissionHelper.hasAudioPermission(requireContext())
                && (!isVideo || PermissionHelper.hasCameraPermission(requireContext()))) {
            placeZegoCall(contact, isVideo);
        } else {
            pendingCallContact = contact;
            pendingCallVideo = isVideo;
            callPermissionLauncher.launch(isVideo
                    ? new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA}
                    : new String[]{Manifest.permission.RECORD_AUDIO});
        }
    }

    private void placeZegoCall(Contact contact, boolean video) {
        boolean sent = ZegoCallHelper.startCall(requireActivity(), contact.getUserId(), contact.getDisplayName(), video,
                () -> {
                    if (isAdded()) Toast.makeText(requireContext(), R.string.chat_media_call_failed, Toast.LENGTH_LONG).show();
                });
        if (!sent) Toast.makeText(requireContext(), R.string.chat_media_call_failed, Toast.LENGTH_LONG).show();
    }

    private void openChat(Contact contact) {
        if (contact == null || TextUtils.isEmpty(contact.getUserId()) || getContext() == null) return;
        Intent intent = new Intent(requireContext(), ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_ID, contact.getUserId());
        intent.putExtra(ChatActivity.EXTRA_TARGET_USER_NAME, contact.getDisplayName());
        startActivity(intent);
    }

    private void setupFilterTabs(View view) {
        filterTabs = new View[]{
                view.findViewById(R.id.tvContactsFilterAll),
                view.findViewById(R.id.tvContactsFilterOnline),
                view.findViewById(R.id.layoutContactsFilterRequests)
        };
        for (int i = 0; i < filterTabs.length; i++) {
            if (filterTabs[i] == null) continue;
            final int tabIndex = i;
            filterTabs[i].setOnClickListener(v -> selectFilter(tabIndex));
        }
    }

    private void setupSearch() {
        if (etContactsSearch == null) return;
        etContactsSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterData(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void observeFriendships() {
        String myUid = AuthRepository.getInstance().getCurrentUserId();
        if (myUid == null) return;
        contactViewModel = new ViewModelProvider(this).get(ContactViewModel.class);
        contactViewModel.getFriendsListState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            if (state.isSuccess() && state.getData() != null) {
                renderContacts(state.getData());
            } else if (state.isError() && isAdded()) {
                Toast.makeText(requireContext(), state.getErrorMessage(), Toast.LENGTH_LONG).show();
            }
        });
        contactViewModel.startListeningToFriends();
        pendingRequestsListener = ContactRepository.getInstance().listenPendingReceivedRequests(myUid,
                new AuthCallback<List<Friendship>>() {
                    @Override public void onSuccess(List<Friendship> requests) {
                        if (!isAdded() || getView() == null) return;
                        pendingRequests.clear();
                        pendingRequests.addAll(requests);
                        updateRequestBadge();
                    }
                    @Override public void onFailure(String error) {
                        if (isAdded() && getView() != null) {
                            Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }

    private void renderContacts(List<User> users) {
        String myUid = AuthRepository.getInstance().getCurrentUserId();
        allContacts.clear();
        onlineContactsList.clear();

        List<Contact> rawContacts = new ArrayList<>();
        for (User user : users) {
            String uid = user.getUserId();
            if (TextUtils.isEmpty(uid) || uid.equals(myUid)) continue;
            String name = TextUtils.isEmpty(user.getDisplayName())
                    ? getString(R.string.chats_unknown_user) : user.getDisplayName();
            String statusText = user.isOnline()
                    ? "online" : (!TextUtils.isEmpty(user.getBio()) ? user.getBio() : "offline");
            Contact contact = new Contact(uid, name, statusText, user.isOnline(),
                    user.getAvatarUrl(), getGroupLetter(name), false);
            rawContacts.add(contact);
            if (user.isOnline()) onlineContactsList.add(contact);
        }

        Collator collator = Collator.getInstance(new Locale("vi", "VN"));
        Collections.sort(rawContacts, (c1, c2) -> collator.compare(c1.getDisplayName(), c2.getDisplayName()));
        allContacts.addAll(rawContacts);
        setEmptyState(allContacts.isEmpty());
        updateOnlineHeader();
        if (onlineAdapter != null) onlineAdapter.setOnlineContacts(onlineContactsList);
        filterData(etContactsSearch != null ? etContactsSearch.getText().toString() : "");
    }

    private void showFriendMenu() {
        String[] options = {getString(R.string.find_friends_title),
                getString(R.string.friend_requests_count, pendingRequests.size())};
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.contacts_add_friend)
                .setItems(options, (dialog, index) -> {
                    if (index == 0) {
                        Intent intent = new Intent(requireContext(), NewChatActivity.class);
                        intent.putExtra(NewChatActivity.EXTRA_FIND_FRIENDS, true);
                        startActivity(intent);
                    } else {
                        showPendingRequests();
                    }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void updateRequestBadge() {
        View root = getView();
        if (root == null) return;
        int count = pendingRequests.size();
        View banner = root.findViewById(R.id.layoutRequestsBanner);
        if (banner != null) banner.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        TextView title = root.findViewById(R.id.tvRequestsTitle);
        if (title != null) title.setText(getString(R.string.contacts_requests_title, count));
        TextView subtitle = root.findViewById(R.id.tvRequestsSubtitle);
        if (subtitle != null) subtitle.setText(R.string.friend_requests_tap_to_view);
    }

    private void showPendingRequests() {
        if (pendingRequests.isEmpty()) {
            Toast.makeText(requireContext(), R.string.friend_requests_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        List<Friendship> requests = new ArrayList<>(pendingRequests);
        List<String> ids = new ArrayList<>();
        for (Friendship request : requests) {
            if (!TextUtils.isEmpty(request.getRequesterId())) ids.add(request.getRequesterId());
        }
        ContactRepository.getInstance().getUsersByIds(ids, new AuthCallback<List<User>>() {
            @Override public void onSuccess(List<User> users) {
                if (!isAdded() || getView() == null) return;
                Map<String, String> names = new HashMap<>();
                for (User user : users) names.put(user.getUserId(), user.getDisplayName());
                String[] labels = new String[requests.size()];
                for (int i = 0; i < requests.size(); i++) {
                    String id = requests.get(i).getRequesterId();
                    String name = names.get(id);
                    labels[i] = TextUtils.isEmpty(name) ? getString(R.string.chats_unknown_user) : name;
                }
                new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.friend_requests_title)
                        .setItems(labels, (dialog, index) -> decideFriendRequest(requests.get(index), labels[index]))
                        .setNegativeButton(R.string.cancel, null).show();
            }
            @Override public void onFailure(String error) {
                if (isAdded() && getView() != null) Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void decideFriendRequest(Friendship request, String name) {
        String myUid = AuthRepository.getInstance().getCurrentUserId();
        if (myUid == null || !myUid.equals(request.getReceiverId()) || TextUtils.isEmpty(request.getFriendshipId())) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(getString(R.string.friend_request_received, name))
                .setPositiveButton(R.string.friend_request_accept, (dialog, which) ->
                        changeFriendRequest(request.getFriendshipId(), true))
                .setNegativeButton(R.string.friend_request_decline, (dialog, which) ->
                        changeFriendRequest(request.getFriendshipId(), false))
                .setNeutralButton(R.string.cancel, null).show();
    }

    private void changeFriendRequest(String friendshipId, boolean accept) {
        AuthCallback<Void> callback = new AuthCallback<Void>() {
            @Override public void onSuccess(Void unused) {
                if (isAdded()) Toast.makeText(requireContext(), accept ? R.string.friend_request_accepted
                        : R.string.friend_request_declined, Toast.LENGTH_SHORT).show();
            }
            @Override public void onFailure(String error) {
                if (isAdded()) Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show();
            }
        };
        if (accept) ContactRepository.getInstance().acceptFriendRequest(friendshipId, callback);
        else ContactRepository.getInstance().removeFriendship(friendshipId, callback);
    }

    private void setEmptyState(boolean empty) {
        int listVisibility = empty ? View.GONE : View.VISIBLE;
        if (layoutContactsEmpty != null) layoutContactsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (layoutContactsFilters != null) layoutContactsFilters.setVisibility(listVisibility);
        if (frameContactsList != null) frameContactsList.setVisibility(listVisibility);
        if (btnAddFriend != null) btnAddFriend.setVisibility(listVisibility);
        if (tvContactsTagline != null) {
            tvContactsTagline.setText(empty ? R.string.contacts_empty_tagline : R.string.contacts_tagline);
        }
    }

    private void inviteFriends() {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, getString(R.string.contacts_invite_text));
        startActivity(Intent.createChooser(share, getString(R.string.contacts_empty_btn_invite)));
    }

    private void updateOnlineHeader() {
        View view = getView();
        if (view == null) return;

        TextView tvOnlineCount = view.findViewById(R.id.tvContactsOnlineCount);
        if (tvOnlineCount != null) {
            View onlineRow = (View) tvOnlineCount.getParent().getParent();
            if (onlineContactsList.isEmpty()) {
                if (onlineRow != null) onlineRow.setVisibility(View.GONE);
            } else {
                if (onlineRow != null) onlineRow.setVisibility(View.VISIBLE);
                tvOnlineCount.setText(getString(R.string.contacts_online_around, onlineContactsList.size()));
            }
        }
    }

    private void filterData(String query) {
        List<Contact> filtered = new ArrayList<>();
        String q = stripAccents(query.trim());

        String currentLetter = "";
        for (Contact c : allContacts) {
            boolean matchesFilter = (selectedFilter == FILTER_ALL)
                    || (selectedFilter == FILTER_ONLINE && c.isOnline());

            boolean matchesSearch = q.isEmpty() || stripAccents(c.getDisplayName()).contains(q);

            if (matchesFilter && matchesSearch) {
                boolean isNewHeader = !c.getGroupLetter().equals(currentLetter);
                Contact item = new Contact(
                        c.getUserId(), c.getDisplayName(), c.getStatusText(),
                        c.isOnline(), c.getAvatarUrl(), c.getGroupLetter(), isNewHeader
                );
                currentLetter = c.getGroupLetter();
                filtered.add(item);
            }
        }

        if (contactsAdapter != null) {
            contactsAdapter.setContacts(filtered);
        }
    }

    private static String stripAccents(String s) {
        if (s == null) return "";
        String normalized = Normalizer.normalize(s, Normalizer.Form.NFD);
        String plain = normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return plain.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.getDefault());
    }

    private static String getGroupLetter(String name) {
        if (name == null || name.trim().isEmpty()) return "#";
        String plain = stripAccents(name.trim());
        if (plain.isEmpty()) return "#";
        char first = Character.toUpperCase(plain.charAt(0));
        if (first >= 'A' && first <= 'Z') {
            return String.valueOf(first);
        }
        return "#";
    }

    /** Đổi tab lọc đang chọn. */
    public void selectFilter(int filter) {
        selectedFilter = filter;
        if (filterTabs == null) return;

        for (int i = 0; i < filterTabs.length; i++) {
            if (filterTabs[i] == null) continue;
            final int tabIndex = i;
            setBackgroundKeepPadding(filterTabs[i], tabIndex == filter ? R.drawable.bg_filter_active : 0);
        }

        filterData(etContactsSearch != null ? etContactsSearch.getText().toString() : "");
    }

    public int getSelectedFilter() {
        return selectedFilter;
    }

    private static void setBackgroundKeepPadding(View view, int resId) {
        int left = view.getPaddingLeft();
        int top = view.getPaddingTop();
        int right = view.getPaddingRight();
        int bottom = view.getPaddingBottom();
        view.setBackgroundResource(resId);
        view.setPadding(left, top, right, bottom);
    }

    public void highlightAlphabet(char active) {
        if (tvAlphabetIndex == null) return;

        String text = tvAlphabetIndex.getText().toString();
        int pos = text.indexOf(Character.toUpperCase(active));

        SpannableString spannable = new SpannableString(text);
        if (pos >= 0) {
            spannable.setSpan(
                    new ForegroundColorSpan(ContextCompat.getColor(
                            tvAlphabetIndex.getContext(), R.color.chatly_blue)),
                    pos, pos + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tvAlphabetIndex.setText(spannable);
    }

    @Override
    public void onDestroyView() {
        if (pendingRequestsListener != null) {
            pendingRequestsListener.remove();
            pendingRequestsListener = null;
        }
        if (contactViewModel != null) contactViewModel.stopListening();
        pendingRequests.clear();
        super.onDestroyView();
        tvAlphabetIndex = null;
        filterTabs = null;
        rcvContacts = null;
        rcvContactsOnline = null;
        etContactsSearch = null;
        layoutContactsEmpty = null;
        layoutContactsFilters = null;
        frameContactsList = null;
        btnAddFriend = null;
        tvContactsTagline = null;
    }
}
