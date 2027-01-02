package com.group12.chatly.data.repository;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.Task;
import com.group12.chatly.data.model.User;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ContactRepositoryUnitTest {

    @Mock
    private FirebaseFirestore mockFirestore;

    @Mock
    private CollectionReference mockCollection;

    private ContactRepository contactRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockFirestore.collection(anyString())).thenReturn(mockCollection);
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
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void loadsAllUsersInBatchesAndCompletesOnce() {
        Query query = mock(Query.class);
        Task<QuerySnapshot> task = mock(Task.class);
        QuerySnapshot snapshot = mock(QuerySnapshot.class);
        when(mockCollection.whereIn(eq("userId"), anyList())).thenReturn(query);
        when(query.get()).thenReturn(task);
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenReturn(task);
        when(snapshot.getDocuments()).thenReturn(Collections.emptyList());

        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 61; i++) ids.add("user-" + i);
        ids.add("user-0");
        AtomicInteger completed = new AtomicInteger();
        contactRepository.getUsersByIds(ids, new AuthCallback<List<User>>() {
            @Override public void onSuccess(List<User> users) { completed.incrementAndGet(); }
            @Override public void onFailure(String error) { throw new AssertionError(error); }
        });

        ArgumentCaptor<List> batches = ArgumentCaptor.forClass(List.class);
        verify(mockCollection, times(3)).whereIn(eq("userId"), batches.capture());
        assertEquals(30, batches.getAllValues().get(0).size());
        assertEquals(30, batches.getAllValues().get(1).size());
        assertEquals(1, batches.getAllValues().get(2).size());
        ArgumentCaptor<OnSuccessListener> listeners = ArgumentCaptor.forClass(OnSuccessListener.class);
        verify(task, times(3)).addOnSuccessListener(listeners.capture());
        listeners.getAllValues().get(0).onSuccess(snapshot);
        listeners.getAllValues().get(1).onSuccess(snapshot);
        assertEquals(0, completed.get());
        listeners.getAllValues().get(2).onSuccess(snapshot);
        assertEquals(1, completed.get());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void failedBatchReportsErrorOnlyOnce() {
        Query query = mock(Query.class);
        Task<QuerySnapshot> task = mock(Task.class);
        when(mockCollection.whereIn(eq("userId"), anyList())).thenReturn(query);
        when(query.get()).thenReturn(task);
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenReturn(task);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 31; i++) ids.add("user-" + i);
        AtomicInteger errors = new AtomicInteger();
        contactRepository.getUsersByIds(ids, new AuthCallback<List<User>>() {
            @Override public void onSuccess(List<User> users) { throw new AssertionError("unexpected success"); }
            @Override public void onFailure(String error) { errors.incrementAndGet(); }
        });
        ArgumentCaptor<OnFailureListener> listeners = ArgumentCaptor.forClass(OnFailureListener.class);
        verify(task, times(2)).addOnFailureListener(listeners.capture());
        listeners.getAllValues().get(0).onFailure(new Exception("first failure"));
        listeners.getAllValues().get(1).onFailure(new Exception("second failure"));
        assertEquals(1, errors.get());
    }
}

