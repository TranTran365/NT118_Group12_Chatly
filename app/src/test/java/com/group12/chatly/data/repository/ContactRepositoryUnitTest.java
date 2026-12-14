package com.group12.chatly.data.repository;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.group12.chatly.data.model.Friendship;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ContactRepositoryUnitTest {

    @Mock
    private FirebaseFirestore mockFirestore;

    @Mock
    private CollectionReference mockCollection;

    @Mock
    private DocumentReference mockDocRef;

    @Mock
    private Task<Void> mockVoidTask;

    @Mock
    private Task<DocumentSnapshot> mockGetTask;

    private ContactRepository contactRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockFirestore.collection(anyString())).thenReturn(mockCollection);
        when(mockCollection.document(anyString())).thenReturn(mockDocRef);
        contactRepository = new ContactRepository(mockFirestore);
    }

    @Test
    public void testGetCompositeFriendshipId() {
        String id1 = ContactRepository.getCompositeFriendshipId("alice", "bob");
        String id2 = ContactRepository.getCompositeFriendshipId("bob", "alice");

        assertEquals("alice_bob", id1);
        assertEquals("alice_bob", id2);
    }

    @Test
    public void testBlockUserSelfFails() {
        AtomicReference<String> error = new AtomicReference<>();
        contactRepository.blockUser("alice", "alice", new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { }
            @Override public void onFailure(String errorMessage) { error.set(errorMessage); }
        });
        assertEquals("Cannot block yourself.", error.get());
    }

    @Test
    public void testBlockUserSuccess() {
        when(mockDocRef.set(any(Friendship.class))).thenReturn(mockVoidTask);
        when(mockVoidTask.addOnSuccessListener(any())).thenReturn(mockVoidTask);
        when(mockVoidTask.addOnFailureListener(any())).thenReturn(mockVoidTask);

        AtomicBoolean success = new AtomicBoolean(false);
        contactRepository.blockUser("alice", "bob", new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { success.set(true); }
            @Override public void onFailure(String errorMessage) { }
        });

        ArgumentCaptor<Friendship> friendshipCaptor = ArgumentCaptor.forClass(Friendship.class);
        verify(mockDocRef).set(friendshipCaptor.capture());
        assertEquals(Friendship.STATUS_BLOCKED, friendshipCaptor.getValue().getStatus());
        assertEquals("alice", friendshipCaptor.getValue().getBlockedBy());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<OnSuccessListener<Void>> successCaptor = ArgumentCaptor.forClass(OnSuccessListener.class);
        verify(mockVoidTask).addOnSuccessListener(successCaptor.capture());
        successCaptor.getValue().onSuccess(null);

        assertTrue(success.get());
    }

    @Test
    public void testUnblockUserRejectedWhenBlockedByOther() {
        when(mockDocRef.get()).thenReturn(mockGetTask);
        when(mockGetTask.addOnSuccessListener(any())).thenReturn(mockGetTask);
        when(mockGetTask.addOnFailureListener(any())).thenReturn(mockGetTask);

        DocumentSnapshot mockSnapshot = mock(DocumentSnapshot.class);
        Friendship blockedByOther = new Friendship("alice_bob", "bob", "alice", Friendship.STATUS_BLOCKED);
        blockedByOther.setBlockedBy("bob");
        when(mockSnapshot.exists()).thenReturn(true);
        when(mockSnapshot.toObject(Friendship.class)).thenReturn(blockedByOther);

        AtomicBoolean succeeded = new AtomicBoolean(false);
        AtomicReference<String> error = new AtomicReference<>();
        contactRepository.unblockUser("alice", "bob", new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { succeeded.set(true); }
            @Override public void onFailure(String errorMessage) { error.set(errorMessage); }
        });

        @SuppressWarnings("unchecked")
        ArgumentCaptor<OnSuccessListener<DocumentSnapshot>> getSuccess = ArgumentCaptor.forClass(OnSuccessListener.class);
        verify(mockGetTask).addOnSuccessListener(getSuccess.capture());
        getSuccess.getValue().onSuccess(mockSnapshot);

        assertFalse(succeeded.get());
        assertEquals("You do not have permission to unblock this user.", error.get());
    }

    @Test
    public void testSendFriendRequestRejectedWhenBlocked() {
        when(mockDocRef.get()).thenReturn(mockGetTask);
        when(mockGetTask.addOnSuccessListener(any())).thenReturn(mockGetTask);
        when(mockGetTask.addOnFailureListener(any())).thenReturn(mockGetTask);

        DocumentSnapshot mockSnapshot = mock(DocumentSnapshot.class);
        Friendship blocked = new Friendship("alice_bob", "alice", "bob", Friendship.STATUS_BLOCKED);
        blocked.setBlockedBy("alice");
        when(mockSnapshot.exists()).thenReturn(true);
        when(mockSnapshot.toObject(Friendship.class)).thenReturn(blocked);

        AtomicBoolean succeeded = new AtomicBoolean(false);
        AtomicReference<String> error = new AtomicReference<>();
        contactRepository.sendFriendRequest("alice", "bob", new AuthCallback<Friendship>() {
            @Override public void onSuccess(Friendship result) { succeeded.set(true); }
            @Override public void onFailure(String errorMessage) { error.set(errorMessage); }
        });

        @SuppressWarnings("unchecked")
        ArgumentCaptor<OnSuccessListener<DocumentSnapshot>> getSuccess = ArgumentCaptor.forClass(OnSuccessListener.class);
        verify(mockGetTask).addOnSuccessListener(getSuccess.capture());
        getSuccess.getValue().onSuccess(mockSnapshot);

        assertFalse(succeeded.get());
        assertEquals("Cannot send friend request to this user.", error.get());
    }
}

