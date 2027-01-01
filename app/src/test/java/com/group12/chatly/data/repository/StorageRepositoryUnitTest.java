package com.group12.chatly.data.repository;

import android.net.Uri;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class StorageRepositoryUnitTest {

    @Mock
    private FirebaseStorage mockStorage;

    @Mock
    private StorageReference mockRootRef;

    @Mock
    private StorageReference mockChildRef;

    @Mock
    private UploadTask mockUploadTask;

    private StorageRepository storageRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockStorage.getReference()).thenReturn(mockRootRef);
        when(mockRootRef.child(anyString())).thenReturn(mockChildRef);
        when(mockChildRef.putFile(any(Uri.class))).thenReturn(mockUploadTask);
        when(mockUploadTask.addOnProgressListener(any())).thenReturn(mockUploadTask);
        when(mockUploadTask.addOnSuccessListener(any())).thenReturn(mockUploadTask);
        when(mockUploadTask.addOnFailureListener(any())).thenReturn(mockUploadTask);
        storageRepository = new StorageRepository(mockStorage);
    }

    @Test
    public void testInitialization() {
        assertNotNull(storageRepository);
        assertNotNull(storageRepository.getFirebaseStorage());
    }

    @Test
    public void testUploadGroupAvatarUsesExpectedPath() {
        Uri mockUri = mock(Uri.class);
        storageRepository.uploadGroupAvatar("group_abc", mockUri, new StorageCallback<String>() {
            @Override public void onProgress(int percentage) { }
            @Override public void onSuccess(String result) { }
            @Override public void onFailure(String errorMessage) { }
        });
        verify(mockRootRef).child("chats/group_abc/avatar/group_avatar.jpg");
    }

    @Test
    public void testDeleteAvatarUsesExpectedPathAndSucceeds() {
        @SuppressWarnings("unchecked")
        Task<Void> mockDeleteTask = mock(Task.class);
        when(mockChildRef.delete()).thenReturn(mockDeleteTask);
        when(mockDeleteTask.addOnSuccessListener(any())).thenReturn(mockDeleteTask);
        when(mockDeleteTask.addOnFailureListener(any())).thenReturn(mockDeleteTask);

        AtomicBoolean deleted = new AtomicBoolean(false);
        storageRepository.deleteAvatar("user_123", new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { deleted.set(true); }
            @Override public void onFailure(String errorMessage) { }
        });

        verify(mockRootRef).child("users/user_123/avatar.jpg");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<OnSuccessListener<Void>> successCaptor = ArgumentCaptor.forClass(OnSuccessListener.class);
        verify(mockDeleteTask).addOnSuccessListener(successCaptor.capture());
        successCaptor.getValue().onSuccess(null);

        assertTrue(deleted.get());
    }

    @Test
    public void testDeleteFileByUrlInvokesStorageDelete() {
        @SuppressWarnings("unchecked")
        Task<Void> mockDeleteTask = mock(Task.class);
        when(mockStorage.getReferenceFromUrl(anyString())).thenReturn(mockChildRef);
        when(mockChildRef.delete()).thenReturn(mockDeleteTask);
        when(mockDeleteTask.addOnSuccessListener(any())).thenReturn(mockDeleteTask);
        when(mockDeleteTask.addOnFailureListener(any())).thenReturn(mockDeleteTask);

        storageRepository.deleteFileByUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/file.jpg", null);
        verify(mockStorage).getReferenceFromUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/file.jpg");
        verify(mockChildRef).delete();
    }
}

