package com.group12.chatly.data.repository;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.model.Message;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ChatRepositoryUnitTest {

    @Mock
    private FirebaseFirestore mockFirestore;

    @Mock
    private StorageRepository mockStorage;

    @Mock
    private CollectionReference mockCollection;

    @Mock
    private CollectionReference mockSubCollection;

    @Mock
    private DocumentReference mockDocRef;

    @Mock
    private DocumentReference mockSubDocRef;

    @Mock
    private Task<Void> mockVoidTask;

    @Mock
    private WriteBatch mockBatch;

    private ChatRepository chatRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockFirestore.collection(anyString())).thenReturn(mockCollection);
        when(mockCollection.document(anyString())).thenReturn(mockDocRef);
        when(mockDocRef.collection(anyString())).thenReturn(mockSubCollection);
        when(mockSubCollection.document()).thenReturn(mockSubDocRef);
        chatRepository = new ChatRepository(mockFirestore, mockStorage);
    }

    @Test
    public void testGetDirectChatId_isDeterministic() {
        String id1 = ChatRepository.getDirectChatId("userA", "userB");
        String id2 = ChatRepository.getDirectChatId("userB", "userA");

        assertEquals("direct_userA_userB", id1);
        assertEquals("direct_userA_userB", id2);
    }

    @Test
    public void testCreateGroupChatSuccess() {
        when(mockDocRef.set(any(Chat.class))).thenReturn(mockVoidTask);
        when(mockVoidTask.addOnSuccessListener(any())).thenReturn(mockVoidTask);
        when(mockVoidTask.addOnFailureListener(any())).thenReturn(mockVoidTask);

        AtomicReference<Chat> createdChat = new AtomicReference<>();
        chatRepository.createGroupChat("creator1", "Study Group", "", Arrays.asList("member1", "member2"),
                new AuthCallback<Chat>() {
                    @Override public void onSuccess(Chat result) { createdChat.set(result); }
                    @Override public void onFailure(String errorMessage) { }
                });

        @SuppressWarnings("unchecked")
        ArgumentCaptor<OnSuccessListener<Void>> successCaptor = ArgumentCaptor.forClass(OnSuccessListener.class);
        verify(mockVoidTask).addOnSuccessListener(successCaptor.capture());
        successCaptor.getValue().onSuccess(null);

        assertNotNull(createdChat.get());
        assertEquals(Chat.TYPE_GROUP, createdChat.get().getType());
        assertEquals("Study Group", createdChat.get().getName());
        assertTrue(createdChat.get().getParticipants().containsAll(Arrays.asList("creator1", "member1", "member2")));
        assertEquals(Arrays.asList("creator1"), createdChat.get().getAdminIds());
    }

    @Test
    public void testSendGroupMessageCommitsBatch() {
        when(mockFirestore.batch()).thenReturn(mockBatch);
        when(mockBatch.commit()).thenReturn(mockVoidTask);
        when(mockVoidTask.addOnSuccessListener(any())).thenReturn(mockVoidTask);
        when(mockVoidTask.addOnFailureListener(any())).thenReturn(mockVoidTask);

        Message msg = Message.newText("creator1", "Alice", "", "Hello team!");
        AtomicBoolean sent = new AtomicBoolean(false);
        chatRepository.sendGroupMessage("group_123", Arrays.asList("creator1", "member1", "member2"), msg,
                new AuthCallback<Void>() {
                    @Override public void onSuccess(Void result) { sent.set(true); }
                    @Override public void onFailure(String errorMessage) { }
                });

        verify(mockBatch).update(any(DocumentReference.class), anyMap());
        verify(mockBatch).set(any(DocumentReference.class), any(Message.class));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<OnSuccessListener<Void>> successCaptor = ArgumentCaptor.forClass(OnSuccessListener.class);
        verify(mockVoidTask).addOnSuccessListener(successCaptor.capture());
        successCaptor.getValue().onSuccess(null);

        assertTrue(sent.get());
    }
}

