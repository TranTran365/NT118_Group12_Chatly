package com.group12.chatly.data.repository;

import android.net.Uri;

import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.assertNotNull;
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
}

