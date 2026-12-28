package com.group12.chatly.data.repository;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import com.group12.chatly.multimedia.MediaTypes;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Repository handling file uploads and downloads with Firebase Storage.
 */
public class StorageRepository {

    private static volatile StorageRepository instance;
    private final FirebaseStorage firebaseStorage;

    public StorageRepository(@NonNull FirebaseStorage firebaseStorage) {
        this.firebaseStorage = firebaseStorage;
    }

    public static StorageRepository getInstance() {
        if (instance == null) {
            synchronized (StorageRepository.class) {
                if (instance == null) {
                    instance = new StorageRepository(FirebaseStorage.getInstance());
                }
            }
        }
        return instance;
    }

    /**
     * Uploads user avatar to /users/{userId}/avatar.jpg.
     *
     * @param userId   User UID
     * @param fileUri  Local image URI
     * @param callback Progress and result callback
     */
    public void uploadAvatar(@NonNull String userId, @NonNull Uri fileUri, @NonNull StorageCallback<String> callback) {
        String path = "users/" + userId + "/avatar.jpg";
        uploadFile(path, fileUri, callback);
    }

    /**
     * Uploads group chat avatar to /chats/{chatId}/avatar/group_avatar.jpg.
     */
    public void uploadGroupAvatar(@NonNull String chatId, @NonNull Uri fileUri, @NonNull StorageCallback<String> callback) {
        String path = "chats/" + chatId + "/avatar/group_avatar.jpg";
        uploadFile(path, fileUri, callback);
    }

    /**
     * Uploads voice audio message (.m4a) to /chats/{chatId}/voices/{uniqueId}.m4a.
     */
    public void uploadVoiceMessage(@NonNull String chatId, @NonNull Uri fileUri, @NonNull StorageCallback<String> callback) {
        String fileName = "voice_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + ".m4a";
        String path = "chats/" + chatId + "/voices/" + fileName;
        uploadFile(path, fileUri, callback);
    }

    /**
     * Uploads media file (image, video, document) to /chats/{chatId}/{mediaType}/{fileName}.
     */
    public void uploadChatMedia(@NonNull String chatId,
                                @NonNull Uri fileUri,
                                @NonNull String mediaType,
                                @NonNull String originalFileName,
                                @NonNull StorageCallback<String> callback) {
        String sanitizedType = mediaType.toLowerCase().trim();
        String uniquePrefix = System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6) + "_";
        String path = "chats/" + chatId + "/" + sanitizedType + "/" + uniquePrefix + MediaTypes.safeFileName(originalFileName);
        uploadFile(path, fileUri, callback);
    }

    /**
     * General upload handler with percentage progress tracking.
     */
    public void uploadFile(@NonNull String storagePath, @NonNull Uri fileUri, @NonNull StorageCallback<String> callback) {
        final AtomicBoolean callbackDispatched = new AtomicBoolean(false);

        StorageReference ref = firebaseStorage.getReference().child(storagePath);
        final UploadTask uploadTask;
        try {
            uploadTask = ref.putFile(fileUri);
        } catch (RuntimeException e) {
            callback.onFailure("File upload failed: " + e.getMessage());
            return;
        }

        uploadTask.addOnProgressListener(snapshot -> {
            long totalBytes = snapshot.getTotalByteCount();
            if (totalBytes > 0) {
                int progress = (int) ((100.0 * snapshot.getBytesTransferred()) / totalBytes);
                callback.onProgress(progress);
            }
        });

        uploadTask.addOnSuccessListener(taskSnapshot -> {
            ref.getDownloadUrl()
                    .addOnSuccessListener(uri -> {
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onSuccess(uri.toString());
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure("Upload succeeded but failed to obtain download URL: " + e.getMessage());
                        }
                    });
        }).addOnFailureListener(e -> {
            if (callbackDispatched.compareAndSet(false, true)) {
                callback.onFailure("File upload failed: " + e.getMessage());
            }
        });
    }

    public FirebaseStorage getFirebaseStorage() {
        return firebaseStorage;
    }

    /**
     * Deletes user avatar from /users/{userId}/avatar.jpg (succeeds if already absent).
     */
    public void deleteAvatar(@NonNull String userId, @Nullable AuthCallback<Void> callback) {
        String path = "users/" + userId + "/avatar.jpg";
        firebaseStorage.getReference().child(path).delete()
                .addOnSuccessListener(unused -> {
                    if (callback != null) callback.onSuccess(null);
                })
                .addOnFailureListener(e -> {
                    if (callback == null) return;
                    if (isObjectNotFound(e)) {
                        callback.onSuccess(null);
                    } else {
                        callback.onFailure(e != null && e.getMessage() != null ? e.getMessage() : "Failed to delete avatar.");
                    }
                });
    }

    /**
     * Attempts to delete a Storage object given its download URL.
     */
    public void deleteFileByUrl(@Nullable String downloadUrl, @Nullable AuthCallback<Void> callback) {
        if (downloadUrl == null || downloadUrl.trim().isEmpty()) {
            if (callback != null) callback.onSuccess(null);
            return;
        }
        try {
            StorageReference ref = firebaseStorage.getReferenceFromUrl(downloadUrl);
            ref.delete()
                    .addOnSuccessListener(unused -> {
                        if (callback != null) callback.onSuccess(null);
                    })
                    .addOnFailureListener(e -> {
                        if (callback == null) return;
                        if (isObjectNotFound(e)) {
                            callback.onSuccess(null);
                        } else {
                            callback.onFailure(e != null && e.getMessage() != null ? e.getMessage() : "Failed to delete file.");
                        }
                    });
        } catch (IllegalArgumentException e) {
            if (callback != null) callback.onFailure("Invalid storage URL.");
        }
    }

    private static boolean isObjectNotFound(@Nullable Exception e) {
        if (e instanceof com.google.firebase.storage.StorageException) {
            int code = ((com.google.firebase.storage.StorageException) e).getErrorCode();
            return code == com.google.firebase.storage.StorageException.ERROR_OBJECT_NOT_FOUND;
        }
        return false;
    }
}

