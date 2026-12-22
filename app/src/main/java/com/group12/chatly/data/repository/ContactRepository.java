package com.group12.chatly.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.group12.chatly.data.model.Friendship;
import com.group12.chatly.data.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
     * Searches users by email, phone, or display name prefix.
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
        firestore.collection(COLLECTION_USERS)
                .orderBy("email")
                .startAt(sanitizedQuery)
                .endAt(sanitizedQuery + "\uf8ff")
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

                    // Fallback to searching by displayName
                    firestore.collection(COLLECTION_USERS)
                            .orderBy("displayName")
                            .startAt(sanitizedQuery)
                            .endAt(sanitizedQuery + "\uf8ff")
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

                                // Final fallback: fetch recent users and check phone/digits fallback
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
                            .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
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

        DocumentReference ref = firestore.collection(COLLECTION_FRIENDSHIPS).document(friendshipId);
        // Transaction: không bao giờ ghi đè doc BLOCKED, kể cả khi vừa bị chặn
        firestore.runTransaction(tx -> {
            Friendship existing = tx.get(ref).toObject(Friendship.class);
            if (existing != null) {
                if (Friendship.STATUS_ACCEPTED.equals(existing.getStatus())) {
                    throw abort("You are already friends with this user.");
                }
                if (Friendship.STATUS_BLOCKED.equals(existing.getStatus())) {
                    throw abort("Can't send a friend request to this user.");
                }
                if (currentUserId.equals(existing.getRequesterId())) {
                    throw abort("Friend request already sent.");
                }
                // Người kia đã gửi trước -> tự chấp nhận
                tx.update(ref, "status", Friendship.STATUS_ACCEPTED, "updatedAt", Timestamp.now());
                existing.setStatus(Friendship.STATUS_ACCEPTED);
                return existing;
            }
            Friendship created = new Friendship(friendshipId, currentUserId, targetUserId,
                    Friendship.STATUS_PENDING);
            tx.set(ref, created);
            return created;
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    private static FirebaseFirestoreException abort(String message) {
        return new FirebaseFirestoreException(message, FirebaseFirestoreException.Code.ABORTED);
    }

    /** Chặn: requesterId = người chặn. Không ghi đè nếu người kia đã chặn mình trước. */
    public void blockUser(@NonNull String me, @NonNull String target, @NonNull AuthCallback<Void> callback) {
        String id = getCompositeFriendshipId(me, target);
        if (id.isEmpty() || me.equals(target)) {
            callback.onFailure("Invalid user ID.");
            return;
        }
        DocumentReference ref = firestore.collection(COLLECTION_FRIENDSHIPS).document(id);
        firestore.runTransaction(tx -> {
            Friendship f = tx.get(ref).toObject(Friendship.class);
            if (f != null && Friendship.STATUS_BLOCKED.equals(f.getStatus())) {
                if (me.equals(f.getRequesterId())) return null;
                throw abort("Can't block this user right now.");
            }
            tx.set(ref, new Friendship(id, me, target, Friendship.STATUS_BLOCKED));
            return null;
        }).addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /** Bỏ chặn = xoá doc, chỉ khi chính mình là người chặn. */
    public void unblockUser(@NonNull String me, @NonNull String target, @NonNull AuthCallback<Void> callback) {
        String id = getCompositeFriendshipId(me, target);
        if (id.isEmpty()) {
            callback.onFailure("Invalid user ID.");
            return;
        }
        DocumentReference ref = firestore.collection(COLLECTION_FRIENDSHIPS).document(id);
        firestore.runTransaction(tx -> {
            Friendship f = tx.get(ref).toObject(Friendship.class);
            if (f != null && Friendship.STATUS_BLOCKED.equals(f.getStatus())
                    && me.equals(f.getRequesterId())) {
                tx.delete(ref);
            }
            return null;
        }).addOnSuccessListener(v -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /** UID bạn bè (đã accept), đọc một lần. */
    public void getFriendIds(@NonNull String me, @NonNull AuthCallback<List<String>> callback) {
        Task<QuerySnapshot> sent = firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", me)
                .whereEqualTo("status", Friendship.STATUS_ACCEPTED).get();
        Task<QuerySnapshot> received = firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("receiverId", me)
                .whereEqualTo("status", Friendship.STATUS_ACCEPTED).get();
        Tasks.<QuerySnapshot>whenAllSuccess(sent, received)
                .addOnSuccessListener(snapshots -> {
                    List<String> ids = new ArrayList<>();
                    for (QuerySnapshot snapshot : snapshots) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Friendship f = doc.toObject(Friendship.class);
                            if (f == null) continue;
                            ids.add(me.equals(f.getRequesterId()) ? f.getReceiverId() : f.getRequesterId());
                        }
                    }
                    callback.onSuccess(ids);
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /** Danh sách mình đã chặn: requesterId == mình && BLOCKED. */
    public void getBlocked(@NonNull String me, @NonNull AuthCallback<List<Friendship>> callback) {
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", me)
                .whereEqualTo("status", Friendship.STATUS_BLOCKED)
                .get()
                .addOnSuccessListener(q -> {
                    List<Friendship> list = new ArrayList<>();
                    for (DocumentSnapshot doc : q.getDocuments()) {
                        Friendship f = doc.toObject(Friendship.class);
                        if (f != null) list.add(f);
                    }
                    callback.onSuccess(list);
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

    public void getPendingSentRequests(@NonNull String currentUserId, @NonNull AuthCallback<List<Friendship>> callback) {
        firestore.collection(COLLECTION_FRIENDSHIPS)
                .whereEqualTo("requesterId", currentUserId)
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

        // Firestore 'whereIn' tối đa 30 phần tử -> chia lô
        List<Task<QuerySnapshot>> tasks = new ArrayList<>();
        for (int i = 0; i < userIds.size(); i += 30) {
            tasks.add(firestore.collection(COLLECTION_USERS)
                    .whereIn("userId", userIds.subList(i, Math.min(userIds.size(), i + 30)))
                    .get());
        }
        Tasks.<QuerySnapshot>whenAllSuccess(tasks)
                .addOnSuccessListener(snapshots -> {
                    List<User> users = new ArrayList<>();
                    for (QuerySnapshot snapshot : snapshots) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            User u = doc.toObject(User.class);
                            if (u != null) users.add(u);
                        }
                    }
                    callback.onSuccess(users);
                })
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }
}
