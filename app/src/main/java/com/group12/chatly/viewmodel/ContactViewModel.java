package com.group12.chatly.viewmodel;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.firestore.ListenerRegistration;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ContactRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ViewModel managing Contacts, Search Users, and Friendship invitations.
 */
public class ContactViewModel extends ViewModel {

    public static class FriendRequestDetail {
        public final Friendship friendship;
        public final User user;

        public FriendRequestDetail(@NonNull Friendship friendship, @NonNull User user) {
            this.friendship = friendship;
            this.user = user;
        }
    }

    private final ContactRepository contactRepository;
    private final AuthRepository authRepository;

    private final MutableLiveData<AuthState<List<User>>> searchResultState = new MutableLiveData<>(AuthState.idle());
    private final MutableLiveData<AuthState<List<User>>> friendsListState = new MutableLiveData<>(AuthState.idle());
    private final MutableLiveData<AuthState<List<Friendship>>> pendingRequestsState = new MutableLiveData<>(AuthState.idle());
    private final MutableLiveData<AuthState<List<FriendRequestDetail>>> receivedRequestDetailsState = new MutableLiveData<>(AuthState.idle());
    private final MutableLiveData<AuthState<List<FriendRequestDetail>>> sentRequestDetailsState = new MutableLiveData<>(AuthState.idle());
    private final MutableLiveData<AuthState<List<User>>> blockedUsersState = new MutableLiveData<>(AuthState.idle());
    private final MutableLiveData<AuthState<Friendship>> sendRequestState = new MutableLiveData<>(AuthState.idle());
    private final MutableLiveData<AuthState<Void>> actionState = new MutableLiveData<>(AuthState.idle());

    private ListenerRegistration requesterListener;
    private ListenerRegistration receiverListener;
    private ListenerRegistration blockedListener;
    private ListenerRegistration pendingReceivedListener;
    private ListenerRegistration pendingSentListener;
    private final List<Friendship> cachedRequesterFriendships = new ArrayList<>();
    private final List<Friendship> cachedReceiverFriendships = new ArrayList<>();

    private final MutableLiveData<AuthState<List<Friendship>>> pendingSentState = new MutableLiveData<>(AuthState.idle());

    public LiveData<AuthState<List<Friendship>>> getPendingSentState() {
        return pendingSentState;
    }

    public void loadPendingSent() {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) return;
        pendingSentState.setValue(AuthState.loading());
        contactRepository.getPendingSentRequests(currentUid, new AuthCallback<List<Friendship>>() {
            @Override
            public void onSuccess(List<Friendship> result) {
                pendingSentState.setValue(AuthState.success(result));
            }

            @Override
            public void onFailure(String errorMessage) {
                pendingSentState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    public ContactViewModel() {
        this(ContactRepository.getInstance(), AuthRepository.getInstance());
    }

    public ContactViewModel(@NonNull ContactRepository contactRepository, @NonNull AuthRepository authRepository) {
        this.contactRepository = contactRepository;
        this.authRepository = authRepository;
    }

    private final MutableLiveData<AuthState<Friendship>> friendshipStatusState = new MutableLiveData<>(AuthState.idle());

    public LiveData<AuthState<List<User>>> getSearchResultState() {
        return searchResultState;
    }

    public LiveData<AuthState<List<User>>> getFriendsListState() {
        return friendsListState;
    }

    public LiveData<AuthState<List<Friendship>>> getPendingRequestsState() {
        return pendingRequestsState;
    }

    public LiveData<AuthState<List<FriendRequestDetail>>> getReceivedRequestDetailsState() {
        return receivedRequestDetailsState;
    }

    public LiveData<AuthState<List<FriendRequestDetail>>> getSentRequestDetailsState() {
        return sentRequestDetailsState;
    }

    public LiveData<AuthState<Friendship>> getSendRequestState() {
        return sendRequestState;
    }

    public LiveData<AuthState<Friendship>> getFriendshipStatusState() {
        return friendshipStatusState;
    }

    public LiveData<AuthState<Void>> getActionState() {
        return actionState;
    }

    public LiveData<AuthState<List<User>>> getBlockedUsersState() {
        return blockedUsersState;
    }

    public void resetActionState() {
        actionState.setValue(AuthState.idle());
    }

    /**
     * Search users by keyword (Email or Display Name).
     */
    public void searchUsers(@NonNull String query) {
        String currentUid = authRepository.getCurrentUserId();
        searchResultState.setValue(AuthState.loading());
        contactRepository.searchUsers(query, currentUid, new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> result) {
                searchResultState.setValue(AuthState.success(result));
            }

            @Override
            public void onFailure(String errorMessage) {
                searchResultState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    /**
     * Sends friend request to target user.
     */
    public void sendFriendRequest(@NonNull String targetUserId) {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) {
            sendRequestState.setValue(AuthState.error("User is not authenticated."));
            return;
        }

        sendRequestState.setValue(AuthState.loading());
        contactRepository.sendFriendRequest(currentUid, targetUserId, new AuthCallback<Friendship>() {
            @Override
            public void onSuccess(Friendship result) {
                sendRequestState.setValue(AuthState.success(result));
                checkFriendshipStatus(targetUserId);
            }

            @Override
            public void onFailure(String errorMessage) {
                sendRequestState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    /**
     * Checks friendship status between current user and target user.
     */
    public void checkFriendshipStatus(@NonNull String targetUserId) {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) return;
        friendshipStatusState.setValue(AuthState.loading());
        contactRepository.getFriendship(currentUid, targetUserId, new AuthCallback<Friendship>() {
            @Override
            public void onSuccess(Friendship result) {
                friendshipStatusState.setValue(AuthState.success(result));
            }

            @Override
            public void onFailure(String errorMessage) {
                friendshipStatusState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    /**
     * Cancels a pending friend request sent to target user.
     */
    public void cancelFriendRequest(@NonNull String targetUserId) {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) return;
        String friendshipId = ContactRepository.getCompositeFriendshipId(currentUid, targetUserId);
        actionState.setValue(AuthState.loading());
        contactRepository.removeFriendship(friendshipId, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                actionState.setValue(AuthState.success(null));
                checkFriendshipStatus(targetUserId);
            }

            @Override
            public void onFailure(String errorMessage) {
                actionState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    /**
     * Accepts received friend request.
     */
    public void acceptFriendRequest(@NonNull String friendshipId) {
        actionState.setValue(AuthState.loading());
        contactRepository.acceptFriendRequest(friendshipId, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                actionState.setValue(AuthState.success(null));
                loadPendingRequests();
            }

            @Override
            public void onFailure(String errorMessage) {
                actionState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    /**
     * Rejects or removes a friend.
     */
    public void removeFriendship(@NonNull String friendshipId) {
        actionState.setValue(AuthState.loading());
        contactRepository.removeFriendship(friendshipId, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                actionState.setValue(AuthState.success(null));
                loadPendingRequests();
            }

            @Override
            public void onFailure(String errorMessage) {
                actionState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    /**
     * Loads pending friend requests received by current user.
     */
    public void loadPendingRequests() {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) return;

        pendingRequestsState.setValue(AuthState.loading());
        contactRepository.getPendingReceivedRequests(currentUid, new AuthCallback<List<Friendship>>() {
            @Override
            public void onSuccess(List<Friendship> result) {
                pendingRequestsState.setValue(AuthState.success(result));
            }

            @Override
            public void onFailure(String errorMessage) {
                pendingRequestsState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    /**
     * Starts listening to accepted friends realtime.
     */
    public void startListeningToFriends() {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) return;

        stopListening();
        friendsListState.setValue(AuthState.loading());

        requesterListener = contactRepository.listenAcceptedAsRequester(currentUid, new AuthCallback<List<Friendship>>() {
            @Override
            public void onSuccess(List<Friendship> result) {
                cachedRequesterFriendships.clear();
                cachedRequesterFriendships.addAll(result);
                combineAndFetchFriendProfiles(currentUid);
            }

            @Override
            public void onFailure(String errorMessage) {
                friendsListState.setValue(AuthState.error(errorMessage));
            }
        });

        receiverListener = contactRepository.listenAcceptedAsReceiver(currentUid, new AuthCallback<List<Friendship>>() {
            @Override
            public void onSuccess(List<Friendship> result) {
                cachedReceiverFriendships.clear();
                cachedReceiverFriendships.addAll(result);
                combineAndFetchFriendProfiles(currentUid);
            }

            @Override
            public void onFailure(String errorMessage) {
                friendsListState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    private void combineAndFetchFriendProfiles(String currentUid) {
        Set<String> friendIds = new HashSet<>();
        for (Friendship f : cachedRequesterFriendships) {
            friendIds.add(f.getReceiverId());
        }
        for (Friendship f : cachedReceiverFriendships) {
            friendIds.add(f.getRequesterId());
        }
        friendIds.remove(currentUid);

        if (friendIds.isEmpty()) {
            friendsListState.setValue(AuthState.success(new ArrayList<>()));
            return;
        }

        contactRepository.getUsersByIds(new ArrayList<>(friendIds), new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> result) {
                friendsListState.setValue(AuthState.success(result));
            }

            @Override
            public void onFailure(String errorMessage) {
                friendsListState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    public void blockUser(@NonNull String targetUserId) {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) {
            actionState.setValue(AuthState.error("User is not authenticated."));
            return;
        }
        actionState.setValue(AuthState.loading());
        contactRepository.blockUser(currentUid, targetUserId, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                actionState.setValue(AuthState.success(null));
                checkFriendshipStatus(targetUserId);
            }

            @Override
            public void onFailure(String errorMessage) {
                actionState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    public void unblockUser(@NonNull String targetUserId) {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) {
            actionState.setValue(AuthState.error("User is not authenticated."));
            return;
        }
        actionState.setValue(AuthState.loading());
        contactRepository.unblockUser(currentUid, targetUserId, new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                actionState.setValue(AuthState.success(null));
                checkFriendshipStatus(targetUserId);
            }

            @Override
            public void onFailure(String errorMessage) {
                actionState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    public void startListeningToBlockedUsers() {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) return;

        stopBlockedListener();
        blockedUsersState.setValue(AuthState.loading());
        blockedListener = contactRepository.listenBlockedUsers(currentUid, new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> result) {
                blockedUsersState.setValue(AuthState.success(result));
            }

            @Override
            public void onFailure(String errorMessage) {
                blockedUsersState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    public void stopBlockedListener() {
        if (blockedListener != null) {
            blockedListener.remove();
            blockedListener = null;
        }
    }

    public void startListeningToFriendRequests() {
        String currentUid = authRepository.getCurrentUserId();
        if (currentUid == null) return;

        stopFriendRequestsListeners();
        receivedRequestDetailsState.setValue(AuthState.loading());
        sentRequestDetailsState.setValue(AuthState.loading());

        pendingReceivedListener = contactRepository.listenPendingReceivedRequests(currentUid, new AuthCallback<List<Friendship>>() {
            @Override
            public void onSuccess(List<Friendship> result) {
                pendingRequestsState.setValue(AuthState.success(result));
                resolveRequestDetails(result, true, receivedRequestDetailsState);
            }

            @Override
            public void onFailure(String errorMessage) {
                pendingRequestsState.setValue(AuthState.error(errorMessage));
                receivedRequestDetailsState.setValue(AuthState.error(errorMessage));
            }
        });

        pendingSentListener = contactRepository.listenPendingSentRequests(currentUid, new AuthCallback<List<Friendship>>() {
            @Override
            public void onSuccess(List<Friendship> result) {
                resolveRequestDetails(result, false, sentRequestDetailsState);
            }

            @Override
            public void onFailure(String errorMessage) {
                sentRequestDetailsState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    private void resolveRequestDetails(@NonNull List<Friendship> friendships,
                                       boolean isReceived,
                                       @NonNull MutableLiveData<AuthState<List<FriendRequestDetail>>> targetState) {
        if (friendships.isEmpty()) {
            targetState.setValue(AuthState.success(new ArrayList<>()));
            return;
        }

        Set<String> userIds = new HashSet<>();
        for (Friendship f : friendships) {
            String peerId = isReceived ? f.getRequesterId() : f.getReceiverId();
            if (peerId != null && !peerId.isEmpty()) {
                userIds.add(peerId);
            }
        }

        if (userIds.isEmpty()) {
            targetState.setValue(AuthState.success(new ArrayList<>()));
            return;
        }

        contactRepository.getUsersByIds(new ArrayList<>(userIds), new AuthCallback<List<User>>() {
            @Override
            public void onSuccess(List<User> users) {
                Map<String, User> userMap = new HashMap<>();
                for (User u : users) {
                    if (u != null && u.getUserId() != null) {
                        userMap.put(u.getUserId(), u);
                    }
                }
                List<FriendRequestDetail> details = new ArrayList<>();
                for (Friendship f : friendships) {
                    String peerId = isReceived ? f.getRequesterId() : f.getReceiverId();
                    User u = peerId != null ? userMap.get(peerId) : null;
                    if (u != null) {
                        details.add(new FriendRequestDetail(f, u));
                    }
                }
                targetState.setValue(AuthState.success(details));
            }

            @Override
            public void onFailure(String errorMessage) {
                targetState.setValue(AuthState.error(errorMessage));
            }
        });
    }

    public void stopFriendRequestsListeners() {
        if (pendingReceivedListener != null) {
            pendingReceivedListener.remove();
            pendingReceivedListener = null;
        }
        if (pendingSentListener != null) {
            pendingSentListener.remove();
            pendingSentListener = null;
        }
    }

    public void stopListening() {
        if (requesterListener != null) {
            requesterListener.remove();
            requesterListener = null;
        }
        if (receiverListener != null) {
            receiverListener.remove();
            receiverListener = null;
        }
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopListening();
        stopBlockedListener();
        stopFriendRequestsListeners();
    }
}

