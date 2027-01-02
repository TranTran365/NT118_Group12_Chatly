package com.group12.chatly.data.repository;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.firestore.SetOptions;
import com.google.android.gms.tasks.Task;
import com.group12.chatly.data.model.Chat;
import com.group12.chatly.data.model.Message;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class ChatRepositoryUnitTest {

    @Mock
    private FirebaseFirestore mockFirestore;

    @Mock
    private StorageRepository mockStorage;

    private ChatRepository chatRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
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
    public void getOrCreateDirectChat_rejectsSameUser() {
        @SuppressWarnings("unchecked") AuthCallback<Chat> callback = org.mockito.Mockito.mock(AuthCallback.class);
        chatRepository.getOrCreateDirectChat("alice", "alice", callback);
        verify(callback).onFailure(any(String.class));
        verifyNoInteractions(mockFirestore);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void getOrCreateDirectChat_reusesExistingConversationWithoutOverwriting() throws Exception {
        CollectionReference chats = org.mockito.Mockito.mock(CollectionReference.class);
        DocumentReference chatRef = org.mockito.Mockito.mock(DocumentReference.class);
        Transaction transaction = org.mockito.Mockito.mock(Transaction.class);
        DocumentSnapshot snapshot = org.mockito.Mockito.mock(DocumentSnapshot.class);
        Task<Chat> task = org.mockito.Mockito.mock(Task.class);
        AuthCallback<Chat> callback = org.mockito.Mockito.mock(AuthCallback.class);
        Chat existing = new Chat();
        existing.setType(Chat.TYPE_DIRECT);
        existing.setParticipants(Arrays.asList("alice", "bob"));
        when(mockFirestore.collection("chats")).thenReturn(chats);
        when(chats.document("direct_alice_bob")).thenReturn(chatRef);
        doReturn(task).when(mockFirestore).runTransaction(any(Transaction.Function.class));
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenReturn(task);
        when(transaction.get(chatRef)).thenReturn(snapshot);
        when(snapshot.exists()).thenReturn(true);
        when(snapshot.toObject(Chat.class)).thenReturn(existing);

        chatRepository.getOrCreateDirectChat("bob", "alice", callback);
        ArgumentCaptor<Transaction.Function> captor = ArgumentCaptor.forClass(Transaction.Function.class);
        verify(mockFirestore).runTransaction(captor.capture());
        assertSame(existing, captor.getValue().apply(transaction));
        assertEquals("direct_alice_bob", existing.getChatId());
        verify(transaction, never()).set(any(DocumentReference.class), any());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void deleteMessage_clearsPrivateFieldsAndMatchingPreview() throws Exception {
        CollectionReference chats = org.mockito.Mockito.mock(CollectionReference.class);
        CollectionReference messages = org.mockito.Mockito.mock(CollectionReference.class);
        DocumentReference chatRef = org.mockito.Mockito.mock(DocumentReference.class);
        DocumentReference messageRef = org.mockito.Mockito.mock(DocumentReference.class);
        DocumentSnapshot chat = org.mockito.Mockito.mock(DocumentSnapshot.class);
        DocumentSnapshot original = org.mockito.Mockito.mock(DocumentSnapshot.class);
        Transaction transaction = org.mockito.Mockito.mock(Transaction.class);
        Task<Void> task = org.mockito.Mockito.mock(Task.class);
        AuthCallback<Void> callback = org.mockito.Mockito.mock(AuthCallback.class);
        when(mockFirestore.collection("chats")).thenReturn(chats);
        when(chats.document("room")).thenReturn(chatRef);
        when(chatRef.collection("messages")).thenReturn(messages);
        when(messages.document("m1")).thenReturn(messageRef);
        doReturn(task).when(mockFirestore).runTransaction(any(Transaction.Function.class));
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenReturn(task);
        when(transaction.get(chatRef)).thenReturn(chat);
        when(transaction.get(messageRef)).thenReturn(original);
        when(original.exists()).thenReturn(true);
        when(chat.get("lastMessage.messageId")).thenReturn("m1");

        chatRepository.deleteMessage("room", "m1", callback);
        ArgumentCaptor<Transaction.Function> captor = ArgumentCaptor.forClass(Transaction.Function.class);
        verify(mockFirestore).runTransaction(captor.capture());
        captor.getValue().apply(transaction);

        ArgumentCaptor<Map> updates = ArgumentCaptor.forClass(Map.class);
        verify(transaction).update(org.mockito.ArgumentMatchers.eq(messageRef), updates.capture());
        assertEquals(true, updates.getValue().get("deleted"));
        assertEquals("", updates.getValue().get("content"));
        assertTrue(updates.getValue().containsKey("caption"));
        assertTrue(updates.getValue().containsKey("fileMetaData"));
        verify(transaction).update(chatRef, "lastMessage.text", "", "lastMessage.type", "DELETED");
    }

    @Test
    @SuppressWarnings("unchecked")
    public void createGroupChat_rejectsDuplicateOrTooFewMembers() {
        AuthCallback<Chat> callback = org.mockito.Mockito.mock(AuthCallback.class);
        chatRepository.createGroupChat("alice", "Demo", null, Arrays.asList("bob", "bob"), callback);
        verify(callback).onFailure(any(String.class));
        verifyNoInteractions(mockFirestore);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sendGroupMessage_updatesAllMembersWithoutChangingTheirOrder() {
        CollectionReference chats = org.mockito.Mockito.mock(CollectionReference.class);
        CollectionReference messages = org.mockito.Mockito.mock(CollectionReference.class);
        DocumentReference chatRef = org.mockito.Mockito.mock(DocumentReference.class);
        DocumentReference messageRef = org.mockito.Mockito.mock(DocumentReference.class);
        WriteBatch batch = org.mockito.Mockito.mock(WriteBatch.class);
        Task<Void> task = org.mockito.Mockito.mock(Task.class);
        AuthCallback<Void> callback = org.mockito.Mockito.mock(AuthCallback.class);
        when(mockFirestore.collection("chats")).thenReturn(chats);
        when(chats.document("group_1")).thenReturn(chatRef);
        when(chatRef.collection("messages")).thenReturn(messages);
        when(messages.document()).thenReturn(messageRef);
        when(messageRef.getId()).thenReturn("m1");
        when(mockFirestore.batch()).thenReturn(batch);
        when(batch.commit()).thenReturn(task);
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenReturn(task);
        Message message = new Message();
        message.setSenderId("bob");
        message.setContent("Hello team");

        chatRepository.sendGroupMessage("group_1", Arrays.asList("carol", "bob", "alice"), message, callback);

        ArgumentCaptor<Map> data = ArgumentCaptor.forClass(Map.class);
        verify(batch).set(eq(chatRef), data.capture(), any(SetOptions.class));
        assertEquals(Chat.TYPE_GROUP, data.getValue().get("type"));
        assertEquals(Arrays.asList("carol", "bob", "alice"), data.getValue().get("participants"));
        Map unread = (Map) data.getValue().get("unreadCount");
        assertEquals(3, unread.size());
        assertEquals(0, unread.get("bob"));
        assertEquals("group_1", message.getChatId());
        assertEquals("m1", message.getMessageId());
        verify(batch).set(messageRef, message);
        verify(batch).commit();
    }
}

