package com.group12.chatly.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.QuerySnapshot;

/**
 * Repository managing contacts, user search, and friendship requests.
 */
public class ContactRepository {

    public static final String COLLECTION_FRIENDSHIPS = "friendships";
    public static final String COLLECTION_USERS = "users";

    private static volatile ContactRepository instance;
    private final FirebaseFirestore firestore;

    public ContactRepository(@NonNull FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public static ContactRepository getInstance() {
        if (instance == null) {
            synchronized (ContactRepository.class) {
                if (instance == null) {
                    instance = new ContactRepository(FirebaseFirestore.getInstance());
                }
            }
        }
        return instance;
    }

    /**
     * Builds a deterministic unique document ID for two users regardless of who initiated.
     */
    public static String getCompositeFriendshipId(@NonNull String userId1, @NonNull String userId2) {
        if (userId1 == null || userId2 == null || userId1.trim().isEmpty() || userId2.trim().isEmpty()) {
            return "";
        }
        return userId1.compareTo(userId2) < 0 ? userId1 + "_" + userId2 : userId2 + "_" + userId1;
    }

    /**
     * Searches users by email or display name prefix (case-insensitive with fallback to legacy fields).
     */
    public void searchUsers(@NonNull String query,
                            @Nullable String currentUserId,
                            @NonNull AuthCallback<List<User>> callback) {
        final String sanitizedQuery = query.trim();
        if (sanitizedQuery.isEmpty()) {
            callback.onSuccess(Collections.emptyList());
            return;
        }

        boolean containsDigits = sanitizedQuery.replaceAll("\\D", "").length() >= 3;

        if (containsDigits) {
            // Search by phoneNumber
            firestore.collection(COLLECTION_USERS)
                    .orderBy("phoneNumber")
                    .startAt(sanitizedQuery)
                    .endAt(sanitizedQuery + "\uf8ff")
                    .limit(20)
                    .get()
                    .addOnSuccessListener(phoneSnapshot -> {
                        List<User> phoneResults = new ArrayList<>();
                        for (DocumentSnapshot doc : phoneSnapshot.getDocuments()) {
                            User user = doc.toObject(User.class);
                            if (user != null && (currentUserId == null || !user.getUserId().equals(currentUserId))) {
                                phoneResults.add(user);
                            }
                        }
                        if (!phoneResults.isEmpty()) {
                            callback.onSuccess(phoneResults);
                        } else {
                            searchByEmailOrName(sanitizedQuery, currentUserId, callback);
                        }
                    })
                    .addOnFailureListener(e -> searchByEmailOrName(sanitizedQuery, currentUserId, callback));
            return;
        }

        searchByEmailOrName(sanitizedQuery, currentUserId, callback);
    }

    private void searchByEmailOrName(@NonNull String sanitizedQuery,
                                     @Nullable String currentUserId,
                                     @NonNull AuthCallback<List<User>> callback) {
        final String lowerQuery = sanitizedQuery.toLowerCase();

        // 1. Tìm theo emailLower (case-insensitive)
        firestore.collection(COLLECTION_USERS)
                .orderBy("emailLower")
                .startAt(lowerQuery)
                .endAt(lowerQuery + "\uf8ff")
                .limit(20)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<User> results = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        User user = doc.toObject(User.class);
                        if (user != null && (currentUserId == null || !user.getUserId().equals(currentUserId))) {
                            results.add(user);
                        }
                    }

                    if (!results.isEmpty()) {
                        callback.onSuccess(results);
                        return;
                    }

                    // 2. Tìm theo displayNameLower (case-insensitive)
                    firestore.collection(COLLECTION_USERS)
                            .orderBy("displayNameLower")
                            .startAt(lowerQuery)
                            .endAt(lowerQuery + "\uf8ff")
                            .limit(20)
                            .get()
                            .addOnSuccessListener(nameSnapshot -> {
                                List<User> nameResults = new ArrayList<>();
                                for (DocumentSnapshot doc : nameSnapshot.getDocuments()) {
                                    User user = doc.toObject(User.class);
                                    if (user != null && (currentUserId == null || !user.getUserId().equals(currentUserId))) {
                                        nameResults.add(user);
                                    }
                                }

                                if (!nameResults.isEmpty()) {
                                    callback.onSuccess(nameResults);
                                    return;
                                }

                                // 3. Fallback sang trường legacy 'email'
                                firestore.collection(COLLECTION_USERS)
                                        .orderBy("email")
                                        .startAt(sanitizedQuery)
                                        .endAt(sanitizedQuery + "\uf8ff")
                                        .limit(20)
                                        .get()
                                        .addOnSuccessListener(legacyEmailSnapshot -> {
                                            List<User> legacyEmailResults = new ArrayList<>();
                                            for (DocumentSnapshot doc : legacyEmailSnapshot.getDocuments()) {
                                                User user = doc.toObject(User.class);
                                                if (user != null && (currentUserId == null || !user.getUserId().equals(currentUserId))) {
                                                    legacyEmailResults.add(user);
                                                }
                                            }

                                            if (!legacyEmailResults.isEmpty()) {
                                                callback.onSuccess(legacyEmailResults);
                                                return;
                                            }

                                            // 4. Fallback sang trường legacy 'displayName'
                                            firestore.collection(COLLECTION_USERS)
                                                    .orderBy("displayName")
                                                    .startAt(sanitizedQuery)
                                                    .endAt(sanitizedQuery + "\uf8ff")
                                                    .limit(20)
                                                    .get()
                                                    .addOnSuccessListener(legacyNameSnapshot -> {
                                                        List<User> legacyNameResults = new ArrayList<>();
                                                        for (DocumentSnapshot doc : legacyNameSnapshot.getDocuments()) {
                                                            User user = doc.toObject(User.class);
                                                            if (user != null && (currentUserId == null || !user.getUserId().equals(currentUserId))) {
                                                                legacyNameResults.add(user);
                                                            }
                                                        }
                                                        if (!legacyNameResults.isEmpty()) {
                                                            callback.onSuccess(legacyNameResults);
                                                            return;
                                                        }

                                                        // 5. Final fallback: fetch recent users and check phone/digits fallback
                                                        firestore.collection(COLLECTION_USERS)
                                                                .limit(50)
                                                                .get()
                                                                .addOnSuccessListener(allSnapshot -> {
                                                                    List<User> fallbackResults = new ArrayList<>();
                                                                    String targetDigits = sanitizedQuery.replaceAll("\\D", "");
                                                                    for (DocumentSnapshot doc : allSnapshot.getDocuments()) {
                                                                        User user = doc.toObject(User.class);
                                                                        if (user != null && (currentUserId == null || !user.getUserId().equals(currentUserId))) {
                                                                            if (!targetDigits.isEmpty() && user.getPhoneNumber() != null) {
                                                                                String uDigits = user.getPhoneNumber().replaceAll("\\D", "");
                                                                                if (uDigits.contains(targetDigits) || targetDigits.contains(uDigits)) {
                                                                                    fallbackResults.add(user);
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                    callback.onSuccess(fallbackResults);
                                                                })
                                                                .addOnFailureListener(e -> callback.onSuccess(Collections.emptyList()));
                                                    })
                                                    .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Search failed."));
                                        })
                                        .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Search failed."));
                            })
                            .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Search failed."));
                })
                .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Search failed."));
    }

    /**
     * Retrieves friendship document between current user and target user if it exists.
     */
    public void getFriendship(@NonNull String currentUserId,
                              @NonNull String targetUserId,
                              @NonNull AuthCallback<Friendship> callback) {
        String friendshipId = getCompositeFriendshipId(currentUserId, targetUserId);
        if (friendshipId.isEmpty()) {
            callback.onSuccess(null);
            return;
        }
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .document(friendshipId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        Friendship f = snapshot.toObject(Friendship.class);
                        callback.onSuccess(f);
                    } else {
                        callback.onSuccess(null);
                    }
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Sends a friend request to target user.
     */
    public void sendFriendRequest(@NonNull String currentUserId,
                                  @NonNull String targetUserId,
                                  @NonNull AuthCallback<Friendship> callback) {
        if (currentUserId.equals(targetUserId)) {
            callback.onFailure("Cannot send friend request to yourself.");
            return;
        }

        String friendshipId = getCompositeFriendshipId(currentUserId, targetUserId);
        if (friendshipId.isEmpty()) {
            callback.onFailure("Invalid user ID.");
            return;
        }

        firestore.collection(COLLECTION_FRIENDSHIPS)
                .document(friendshipId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        Friendship existing = snapshot.toObject(Friendship.class);
                        if (existing != null) {
                            if (Friendship.STATUS_ACCEPTED.equals(existing.getStatus())) {
                                callback.onFailure("You are already friends with this user.");
                                return;
                            } else if (Friendship.STATUS_BLOCKED.equals(existing.getStatus())) {
                                callback.onFailure("Cannot send friend request to this user.");
                                return;
                            } else if (Friendship.STATUS_PENDING.equals(existing.getStatus())) {
                                if (existing.getRequesterId().equals(currentUserId)) {
                                    callback.onFailure("Friend request already sent.");
                                } else {
                                    // The other user already requested friendship -> auto-accept
                                    acceptFriendRequest(friendshipId, new AuthCallback<Void>() {
                                        @Override
                                        public void onSuccess(Void result) {
                                            existing.setStatus(Friendship.STATUS_ACCEPTED);
                                            callback.onSuccess(existing);
                                        }

                                        @Override
                                        public void onFailure(String errorMessage) {
                                            callback.onFailure(errorMessage);
                                        }
                                    });
                                }
                                return;
                            }
                        }
                    }

                    // Create new friend request
                    Friendship friendship = new Friendship(friendshipId, currentUserId, targetUserId, Friendship.STATUS_PENDING);
                    firestore.collection(COLLECTION_FRIENDSHIPS)
                            .document(friendshipId)
                            .set(friendship)
                            .addOnSuccessListener(aVoid -> callback.onSuccess(friendship))
                            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Accepts a pending friend request.
     */
    public void acceptFriendRequest(@NonNull String friendshipId, @NonNull AuthCallback<Void> callback) {
        if (friendshipId.isEmpty()) {
            callback.onFailure("Invalid friendship ID.");
            return;
        }
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .document(friendshipId)
                .update("status", Friendship.STATUS_ACCEPTED, "updatedAt", Timestamp.now())
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Rejects or removes a friendship.
     */
    public void removeFriendship(@NonNull String friendshipId, @NonNull AuthCallback<Void> callback) {
        if (friendshipId.isEmpty()) {
            callback.onFailure("Invalid friendship ID.");
            return;
        }
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .document(friendshipId)
                .delete()
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Gets pending friend requests received by current user.
     */
    public void getPendingReceivedRequests(@NonNull String currentUserId, @NonNull AuthCallback<List<Friendship>> callback) {
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("receiverId", currentUserId)
                .whereEqualTo("status", Friendship.STATUS_PENDING)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Friendship> list = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Friendship f = doc.toObject(Friendship.class);
                        if (f != null) list.add(f);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Gets pending friend requests sent by current user.
     */
    public void getPendingSentRequests(@NonNull String currentUserId, @NonNull AuthCallback<List<Friendship>> callback) {
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", currentUserId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Friendship> list = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Friendship f = doc.toObject(Friendship.class);
                        if (f != null && Friendship.STATUS_PENDING.equals(f.getStatus())) list.add(f);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Failed to load sent requests."));
    }

    /**
     * Realtime listener for pending friend requests received by current user.
     */
    public ListenerRegistration listenPendingReceivedRequests(@NonNull String currentUserId,
                                                            @NonNull AuthCallback<List<Friendship>> callback) {
        return firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("receiverId", currentUserId)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    List<Friendship> list = new ArrayList<>();
                    if (value != null) {
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f != null && Friendship.STATUS_PENDING.equals(f.getStatus())) {
                                list.add(f);
                            }
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    /**
     * Realtime listener for pending friend requests sent by current user.
     */
    public ListenerRegistration listenPendingSentRequests(@NonNull String currentUserId,
                                                        @NonNull AuthCallback<List<Friendship>> callback) {
        return firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", currentUserId)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    List<Friendship> list = new ArrayList<>();
                    if (value != null) {
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f != null && Friendship.STATUS_PENDING.equals(f.getStatus())) {
                                list.add(f);
                            }
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    /**
     * Realtime listener for accepted friendships where current user is requester.
     */
    public ListenerRegistration listenAcceptedAsRequester(@NonNull String currentUserId,
                                                          @NonNull AuthCallback<List<Friendship>> callback) {
        return firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", currentUserId)
                .whereEqualTo("status", Friendship.STATUS_ACCEPTED)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    List<Friendship> list = new ArrayList<>();
                    if (value != null) {
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f != null) list.add(f);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    /**
     * Realtime listener for accepted friendships where current user is receiver.
     */
    public ListenerRegistration listenAcceptedAsReceiver(@NonNull String currentUserId,
                                                         @NonNull AuthCallback<List<Friendship>> callback) {
        return firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("receiverId", currentUserId)
                .whereEqualTo("status", Friendship.STATUS_ACCEPTED)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    List<Friendship> list = new ArrayList<>();
                    if (value != null) {
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f != null) list.add(f);
                        }
                    }
                    callback.onSuccess(list);
                });
    }

    /**
     * Fetches User documents by list of user IDs.
     */
    public void getUsersByIds(@NonNull List<String> userIds, @NonNull AuthCallback<List<User>> callback) {
        if (userIds.isEmpty()) {
            callback.onSuccess(Collections.emptyList());
            return;
        }

        // Firestore 'whereIn' supports up to 30 items
        List<String> batch = userIds.subList(0, Math.min(userIds.size(), 30));
        firestore.collection(COLLECTION_USERS)
                .whereIn("userId", batch)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<User> users = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        User u = doc.toObject(User.class);
                        if (u != null) users.add(u);
                    }
                    callback.onSuccess(users);
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Blocks a user by storing a BLOCKED friendship document marked with blockedBy = currentUserId.
     */
    public void blockUser(@NonNull String currentUserId,
                          @NonNull String targetUserId,
                          @NonNull AuthCallback<Void> callback) {
        if (currentUserId.equals(targetUserId)) {
            callback.onFailure("Cannot block yourself.");
            return;
        }

        String friendshipId = getCompositeFriendshipId(currentUserId, targetUserId);
        if (friendshipId.isEmpty()) {
            callback.onFailure("Invalid user ID.");
            return;
        }

        Friendship blocked = new Friendship(friendshipId, currentUserId, targetUserId, Friendship.STATUS_BLOCKED);
        blocked.setBlockedBy(currentUserId);

        com.google.firebase.firestore.DocumentReference friendshipRef =
                firestore.collection(COLLECTION_FRIENDSHIPS).document(friendshipId);
        friendshipRef.get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        // Keep the original creation time and pair IDs immutable.
                        friendshipRef.update("status", Friendship.STATUS_BLOCKED,
                                        "requesterId", currentUserId,
                                        "receiverId", targetUserId,
                                        "blockedBy", currentUserId,
                                        "updatedAt", Timestamp.now())
                                .addOnSuccessListener(unused -> callback.onSuccess(null))
                                .addOnFailureListener(e -> callback.onFailure(
                                        e != null ? e.getMessage() : "Failed to block user."));
                    } else {
                        friendshipRef.set(blocked)
                                .addOnSuccessListener(unused -> callback.onSuccess(null))
                                .addOnFailureListener(e -> callback.onFailure(
                                        e != null ? e.getMessage() : "Failed to block user."));
                    }
                })
                .addOnFailureListener(e -> callback.onFailure(
                        e != null ? e.getMessage() : "Failed to load friendship."));
    }

    /**
     * Unblocks a user previously blocked by currentUserId.
     */
    public void unblockUser(@NonNull String currentUserId,
                            @NonNull String targetUserId,
                            @NonNull AuthCallback<Void> callback) {
        String friendshipId = getCompositeFriendshipId(currentUserId, targetUserId);
        if (friendshipId.isEmpty()) {
            callback.onFailure("Invalid user ID.");
            return;
        }

        firestore.collection(COLLECTION_FRIENDSHIPS)
                .document(friendshipId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot == null || !snapshot.exists()) {
                        callback.onSuccess(null);
                        return;
                    }
                    Friendship existing = snapshot.toObject(Friendship.class);
                    if (existing != null && Friendship.STATUS_BLOCKED.equals(existing.getStatus())) {
                        String blocker = existing.getBlockedBy();
                        if (blocker != null && !blocker.equals(currentUserId)) {
                            callback.onFailure("You do not have permission to unblock this user.");
                            return;
                        }
                    }
                    firestore.collection(COLLECTION_FRIENDSHIPS)
                            .document(friendshipId)
                            .delete()
                            .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                            .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Failed to unblock user."));
                })
                .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Failed to unblock user."));
    }

    /**
     * Realtime listener for users blocked by currentUserId.
     */
    public ListenerRegistration listenBlockedUsers(@NonNull String currentUserId,
                                                   @NonNull AuthCallback<List<User>> callback) {
        return firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", currentUserId)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    List<String> blockedIds = new ArrayList<>();
                    if (value != null) {
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f != null && Friendship.STATUS_BLOCKED.equals(f.getStatus())) {
                                String targetId = currentUserId.equals(f.getRequesterId())
                                        ? f.getReceiverId()
                                        : f.getRequesterId();
                                if (targetId != null && !targetId.isEmpty() && !targetId.equals(currentUserId)) {
                                    blockedIds.add(targetId);
                                }
                            }
                        }
                    }
                    if (blockedIds.isEmpty()) {
                        callback.onSuccess(Collections.emptyList());
                        return;
                    }
                    getUsersByIds(blockedIds, callback);
                });
    }

    /**
     * Fetches friendships blocked by currentUserId.
     */
    public void getBlocked(@NonNull String currentUserId, @NonNull AuthCallback<List<Friendship>> callback) {
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", currentUserId)
                .whereEqualTo("status", Friendship.STATUS_BLOCKED)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Friendship> list = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f != null) {
                                list.add(f);
                            }
                        }
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Failed to load blocked users."));
    }

    /**
     * Fetches all friend user IDs (accepted friendships where current user is requester or receiver).
     */
    public void getFriendIds(@NonNull String currentUserId, @NonNull AuthCallback<List<String>> callback) {
        Task<QuerySnapshot> sent = firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", currentUserId)
                .whereEqualTo("status", Friendship.STATUS_ACCEPTED).get();
        Task<QuerySnapshot> received = firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("receiverId", currentUserId)
                .whereEqualTo("status", Friendship.STATUS_ACCEPTED).get();

        Tasks.<QuerySnapshot>whenAllSuccess(sent, received)
                .addOnSuccessListener(snapshots -> {
                    List<String> ids = new ArrayList<>();
                    for (QuerySnapshot snapshot : snapshots) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f == null) continue;
                            ids.add(currentUserId.equals(f.getRequesterId())
                                    ? f.getReceiverId() : f.getRequesterId());
                        }
                    }
                    callback.onSuccess(ids);
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }
}

