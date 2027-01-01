package com.group12.chatly.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.installations.FirebaseInstallations;
import com.group12.chatly.data.model.User;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.HashMap;
import java.util.Map;

/**
 * Repository responsible for user authentication and user profile management in Firebase.
 */
public class AuthRepository {

    public static final String COLLECTION_USERS = "users";
    private static volatile AuthRepository instance;

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public AuthRepository(@NonNull FirebaseAuth firebaseAuth, @NonNull FirebaseFirestore firestore) {
        this.firebaseAuth = firebaseAuth;
        this.firestore = firestore;
    }

    public static AuthRepository getInstance() {
        if (instance == null) {
            synchronized (AuthRepository.class) {
                if (instance == null) {
                    instance = new AuthRepository(
                            FirebaseAuth.getInstance(),
                            FirebaseFirestore.getInstance()
                    );
                }
            }
        }
        return instance;
    }

    /**
     * Check if a user is currently signed in.
     */
    public boolean isUserLoggedIn() {
        return firebaseAuth.getCurrentUser() != null;
    }

    /**
     * Returns the currently signed-in FirebaseUser.
     */
    @Nullable
    public FirebaseUser getCurrentUser() {
        return firebaseAuth.getCurrentUser();
    }

    /**
     * Returns the UID of the currently signed-in user, or null if none.
     */
    @Nullable
    public String getCurrentUserId() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    /**
     * Registers a new user with email, password, and display name.
     * Updates Firebase Auth profile and creates a document in Firestore 'users'.
     */
    public void registerWithEmail(@NonNull String fullName,
                                  @NonNull String email,
                                  @NonNull String password,
                                  @NonNull AuthCallback<User> callback) {
        final AtomicBoolean callbackDispatched = new AtomicBoolean(false);

        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        String errorMsg = task.getException() != null && task.getException().getMessage() != null
                                ? task.getException().getMessage()
                                : "Registration failed.";
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure(errorMsg);
                        }
                        return;
                    }

                    FirebaseUser firebaseUser = task.getResult().getUser();
                    if (firebaseUser == null) {
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure("Failed to retrieve user after registration.");
                        }
                        return;
                    }

                    // Send Firebase Email Verification
                    try {
                        com.google.android.gms.tasks.Task<Void> verificationTask = firebaseUser.sendEmailVerification();
                        if (verificationTask != null) {
                            verificationTask.addOnFailureListener(e ->
                                android.util.Log.e("AuthRepository", "Failed to send initial email verification: " + e.getMessage(), e)
                            );
                        }
                    } catch (Exception e) {
                        android.util.Log.e("AuthRepository", "Exception when sending email verification: " + e.getMessage(), e);
                    }

                    UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                            .setDisplayName(fullName)
                            .build();

                    firebaseUser.updateProfile(profileUpdates).addOnCompleteListener(updateTask -> {
                        User newUser = new User(firebaseUser.getUid(), fullName, email);

                        firestore.collection(COLLECTION_USERS)
                                .document(newUser.getUserId())
                                .set(newUser)
                                .addOnSuccessListener(aVoid -> {
                                    if (callbackDispatched.compareAndSet(false, true)) {
                                        callback.onSuccess(newUser);
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    String errorMsg = e != null && e.getMessage() != null
                                            ? "Account created, but failed to save user profile: " + e.getMessage()
                                            : "Account created, but failed to save user profile in Firestore.";
                                    if (callbackDispatched.compareAndSet(false, true)) {
                                        callback.onFailure(errorMsg);
                                    }
                                });
                    });
                });
    }

    /**
     * Signs in an existing user with email and password.
     */
    public void loginWithEmail(@NonNull String email,
                               @NonNull String password,
                               @NonNull AuthCallback<User> callback) {
        final AtomicBoolean callbackDispatched = new AtomicBoolean(false);

        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        String errorMsg = task.getException() != null && task.getException().getMessage() != null
                                ? task.getException().getMessage()
                                : "Sign in failed.";
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure(errorMsg);
                        }
                        return;
                    }

                    FirebaseUser firebaseUser = task.getResult().getUser();
                    if (firebaseUser == null) {
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure("User profile not found.");
                        }
                        return;
                    }

                    getCurrentUserProfile(new AuthCallback<User>() {
                        @Override
                        public void onSuccess(User result) {
                            if (callbackDispatched.compareAndSet(false, true)) {
                                callback.onSuccess(result);
                            }
                        }

                        @Override
                        public void onFailure(String errorMessage) {
                            if (callbackDispatched.compareAndSet(false, true)) {
                                callback.onFailure(errorMessage);
                            }
                        }
                    });
                });
    }

    /**
     * Signs in with Google using ID Token.
     * If user document does not exist in Firestore, creates it automatically.
     */
    public void signInWithGoogleIdToken(@NonNull String idToken,
                                        @NonNull AuthCallback<User> callback) {
        final AtomicBoolean callbackDispatched = new AtomicBoolean(false);

        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        firebaseAuth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null) {
                        String errorMsg = task.getException() != null && task.getException().getMessage() != null
                                ? task.getException().getMessage()
                                : "Google sign-in failed.";
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure(errorMsg);
                        }
                        return;
                    }

                    FirebaseUser firebaseUser = task.getResult().getUser();
                    if (firebaseUser == null) {
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure("User not found after Google authentication.");
                        }
                        return;
                    }

                    // Check if document already exists in Firestore
                    firestore.collection(COLLECTION_USERS)
                            .document(firebaseUser.getUid())
                            .get()
                            .addOnCompleteListener(getTask -> {
                                if (getTask.isSuccessful() && getTask.getResult() != null && getTask.getResult().exists()) {
                                    User existingUser = getTask.getResult().toObject(User.class);
                                    if (existingUser != null) {
                                        if (callbackDispatched.compareAndSet(false, true)) {
                                            callback.onSuccess(existingUser);
                                        }
                                        return;
                                    }
                                }

                                // First time login: Create new user profile in Firestore
                                String displayName = firebaseUser.getDisplayName() != null ? firebaseUser.getDisplayName() : "Chatly User";
                                String email = firebaseUser.getEmail() != null ? firebaseUser.getEmail() : "";
                                User newUser = new User(firebaseUser.getUid(), displayName, email);
                                if (firebaseUser.getPhotoUrl() != null) {
                                    newUser.setAvatarUrl(firebaseUser.getPhotoUrl().toString());
                                }
                                if (firebaseUser.getPhoneNumber() != null) {
                                    newUser.setPhoneNumber(firebaseUser.getPhoneNumber());
                                }

                                firestore.collection(COLLECTION_USERS)
                                        .document(newUser.getUserId())
                                        .set(newUser)
                                        .addOnSuccessListener(aVoid -> {
                                            if (callbackDispatched.compareAndSet(false, true)) {
                                                callback.onSuccess(newUser);
                                            }
                                        })
                                        .addOnFailureListener(e -> {
                                            if (callbackDispatched.compareAndSet(false, true)) {
                                                callback.onFailure("Failed to initialize Google user profile in Firestore: " + e.getMessage());
                                            }
                                        });
                            });
                });
    }

    /**
     * Sends password reset email.
     */
    public void sendPasswordResetEmail(@NonNull String email,
                                       @NonNull AuthCallback<Void> callback) {
        final AtomicBoolean callbackDispatched = new AtomicBoolean(false);

        if (email.trim().isEmpty()) {
            callback.onFailure("Email cannot be empty.");
            return;
        }

        firebaseAuth.sendPasswordResetEmail(email.trim())
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onSuccess(null);
                        }
                    } else {
                        String errorMsg = task.getException() != null && task.getException().getMessage() != null
                                ? task.getException().getMessage()
                                : "Failed to send password reset email.";
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure(errorMsg);
                        }
                    }
                });
    }

    /**
     * Fetches the current user profile from Firestore.
     */
    public void getCurrentUserProfile(@NonNull AuthCallback<User> callback) {
        final AtomicBoolean callbackDispatched = new AtomicBoolean(false);

        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.onFailure("No user is currently authenticated.");
            return;
        }

        firestore.collection(COLLECTION_USERS)
                .document(firebaseUser.getUid())
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        DocumentSnapshot snapshot = task.getResult();
                        if (snapshot != null && snapshot.exists()) {
                            User user = snapshot.toObject(User.class);
                            if (user != null) {
                                String authEmail = firebaseUser.getEmail();
                                if (authEmail != null && !authEmail.trim().isEmpty()
                                        && !authEmail.trim().equalsIgnoreCase(user.getEmail())) {
                                    user.setEmail(authEmail.trim());
                                    java.util.Map<String, Object> emailSync = new java.util.HashMap<>();
                                    emailSync.put("email", user.getEmail());
                                    emailSync.put("emailLower", user.getEmailLower());
                                    firestore.collection(COLLECTION_USERS)
                                            .document(firebaseUser.getUid())
                                            .update(emailSync);
                                }
                                if (callbackDispatched.compareAndSet(false, true)) {
                                    callback.onSuccess(user);
                                }
                                return;
                            }
                        }
                        // Fallback user from Firebase Auth if Firestore document is missing
                        String name = firebaseUser.getDisplayName() != null ? firebaseUser.getDisplayName() : "";
                        String email = firebaseUser.getEmail() != null ? firebaseUser.getEmail() : "";
                        User fallbackUser = new User(firebaseUser.getUid(), name, email);
                        if (firebaseUser.getPhotoUrl() != null) {
                            fallbackUser.setAvatarUrl(firebaseUser.getPhotoUrl().toString());
                        }
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onSuccess(fallbackUser);
                        }
                    } else {
                        String errorMsg = task.getException() != null && task.getException().getMessage() != null
                                ? task.getException().getMessage()
                                : "Failed to load user profile.";
                        if (callbackDispatched.compareAndSet(false, true)) {
                            callback.onFailure(errorMsg);
                        }
                    }
                });
    }

    /**
     * Updates user profile attributes in Firestore.
     */
    public void updateUserProfile(@Nullable String displayName,
                                  @Nullable String bio,
                                  @Nullable String avatarUrl,
                                  @NonNull AuthCallback<Void> callback) {
        String uid = getCurrentUserId();
        if (uid == null) {
            callback.onFailure("User is not authenticated.");
            return;
        }

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        if (displayName != null) {
            updates.put("displayName", displayName);
            updates.put("displayNameLower", displayName.toLowerCase().trim());
        }
        if (bio != null) updates.put("bio", bio);
        if (avatarUrl != null) updates.put("avatarUrl", avatarUrl);

        if (updates.isEmpty()) {
            callback.onSuccess(null);
            return;
        }

        firestore.collection(COLLECTION_USERS)
                .document(uid)
                .update(updates)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onFailure(e.getMessage() != null ? e.getMessage() : "Failed to update profile."));
    }

    /**
     * Updates the user's online status and lastSeen timestamp.
     */
    public void updateOnlineStatus(boolean isOnline) {
        String uid = getCurrentUserId();
        if (uid == null) return;

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("isOnline", isOnline);
        updates.put("lastSeen", com.google.firebase.Timestamp.now());

        try {
            firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .update(updates);
        } catch (Exception ignored) {
        }
    }

    /** Stores this installation's token in a private per-user device document. */
    public void updateFcmToken(@NonNull String token, @Nullable AuthCallback<Void> callback) {
        String uid = getCurrentUserId();
        if (uid == null) {
            if (callback != null) callback.onFailure("User is not authenticated.");
            return;
        }
        FirebaseInstallations.getInstance().getId()
                .addOnSuccessListener(installationId -> {
                    Map<String, Object> device = new HashMap<>();
                    device.put("fcmToken", token);
                    device.put("updatedAt", FieldValue.serverTimestamp());
                    firestore.collection(COLLECTION_USERS).document(uid)
                            .collection("devices").document(installationId)
                            .set(device)
                            .addOnSuccessListener(unused -> {
                                com.google.firebase.firestore.DocumentReference userRef =
                                        firestore.collection(COLLECTION_USERS).document(uid);
                                userRef.collection("devices").whereEqualTo("fcmToken", token).get()
                                        .addOnSuccessListener(snapshot -> {
                                            com.google.firebase.firestore.WriteBatch batch = firestore.batch();
                                            int staleDeviceCount = 0;
                                            for (DocumentSnapshot oldDevice : snapshot.getDocuments()) {
                                                if (!installationId.equals(oldDevice.getId())) {
                                                    batch.delete(oldDevice.getReference());
                                                    staleDeviceCount++;
                                                }
                                            }
                                            if (staleDeviceCount == 0) {
                                                removeLegacyPublicToken(userRef, callback);
                                            } else {
                                                batch.commit().addOnCompleteListener(cleanupTask ->
                                                        removeLegacyPublicToken(userRef, callback));
                                            }
                                        })
                                        .addOnFailureListener(e -> {
                                            if (callback != null) callback.onFailure(
                                                    e != null ? e.getMessage() : "Failed to clean old device tokens.");
                                        });
                            })
                            .addOnFailureListener(e -> {
                                if (callback != null) callback.onFailure(
                                        e != null ? e.getMessage() : "Failed to save FCM device token.");
                            });
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onFailure(
                            e != null ? e.getMessage() : "Failed to identify this app installation.");
                });
    }

    private void removeLegacyPublicToken(
            @NonNull com.google.firebase.firestore.DocumentReference userRef,
            @Nullable AuthCallback<Void> callback) {
        userRef.get().addOnSuccessListener(snapshot -> {
            if (!snapshot.contains("fcmToken")) {
                if (callback != null) callback.onSuccess(null);
                return;
            }
            userRef.update("fcmToken", FieldValue.delete())
                    .addOnSuccessListener(unused -> {
                        if (callback != null) callback.onSuccess(null);
                    })
                    .addOnFailureListener(e -> {
                        if (callback != null) callback.onFailure(
                                e != null ? e.getMessage() : "Failed to remove legacy public token.");
                    });
        }).addOnFailureListener(e -> {
            if (callback != null) callback.onFailure(
                    e != null ? e.getMessage() : "Failed to inspect legacy user token.");
        });
    }

    /**
     * Retrieves the current FCM token from FirebaseMessaging and syncs it to Firestore.
     */
    public void syncCurrentFcmToken() {
        String uid = getCurrentUserId();
        if (uid == null) return;

        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken()
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful() && task.getResult() != null) {
                            String token = task.getResult();
                            updateFcmToken(token, null);
                        }
                    });
        } catch (Exception ignored) {
            // FirebaseApp might not be initialized in Unit tests
        }
    }

    /**
     * Signs out the current user.
     */
    public void logout() {
        logout(null);
    }

    public void logout(@Nullable Runnable onDone) {
        updateOnlineStatus(false);
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            firebaseAuth.signOut();
            if (onDone != null) onDone.run();
            return;
        }

        AtomicBoolean done = new AtomicBoolean(false);
        Runnable finish = () -> {
            if (done.compareAndSet(false, true)) {
                try {
                    com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken();
                } catch (Exception ignored) {
                }
                firebaseAuth.signOut();
                if (onDone != null) onDone.run();
            }
        };

        try {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(finish, 3000);
        } catch (Exception ignored) {
            // Might fail in JVM unit tests where Looper isn't mocked
        }

        String uid = user.getUid();
        try {
            FirebaseInstallations.getInstance().getId().addOnCompleteListener(task -> {
                if (!task.isSuccessful() || task.getResult() == null) {
                    finish.run();
                    return;
                }
                String installationId = task.getResult();
                com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken()
                        .addOnCompleteListener(tokenTask -> {
                            com.google.firebase.firestore.CollectionReference devices =
                                    firestore.collection(COLLECTION_USERS).document(uid).collection("devices");
                            devices.get().addOnCompleteListener(devicesTask -> {
                                if (devicesTask.isSuccessful() && devicesTask.getResult() != null) {
                                    com.google.firebase.firestore.WriteBatch batch = firestore.batch();
                                    int deviceCount = 0;
                                    for (DocumentSnapshot device : devicesTask.getResult().getDocuments()) {
                                        String storedToken = device.getString("fcmToken");
                                        boolean currentInstallation = installationId.equals(device.getId());
                                        boolean currentToken = tokenTask.isSuccessful()
                                                && tokenTask.getResult() != null
                                                && tokenTask.getResult().equals(storedToken);
                                        if (currentInstallation || currentToken) {
                                            batch.delete(device.getReference());
                                            deviceCount++;
                                        }
                                    }
                                    if (deviceCount == 0) {
                                        finish.run();
                                    } else {
                                        batch.commit().addOnCompleteListener(unused -> finish.run());
                                    }
                                } else {
                                    finish.run();
                                }
                            });
                        });
            });
        } catch (Exception ignored) {
            finish.run();
        }
    }

    /**
     * Cập nhật thông tin profile (Tên, Bio, SĐT) lên Firestore.
     */
    public void updateProfileDetails(@NonNull String fullName,
                                  @NonNull String bio,
                                  @NonNull String phone,
                                  @NonNull AuthCallback<User> callback) {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.onFailure("No authenticated user.");
            return;
        }

        String uid = firebaseUser.getUid();
        firestore.collection(COLLECTION_USERS)
                .document(uid)
                .update("displayName", fullName,
                        "displayNameLower", fullName.toLowerCase().trim(),
                        "bio", bio,
                        "phoneNumber", phone)
                .addOnSuccessListener(aVoid -> getCurrentUserProfile(callback))
                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
    }

    /**
     * Updates only the user's phone number in Firestore.
     */
    public void updatePhoneNumber(@NonNull String phone, @NonNull AuthCallback<Void> callback) {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.onFailure("No user is currently authenticated.");
            return;
        }
        String trimmed = phone.trim();
        firestore.collection(COLLECTION_USERS)
                .document(firebaseUser.getUid())
                .update("phoneNumber", trimmed)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Failed to update phone number."));
    }

    public void updateNotificationPreference(boolean enabled, @NonNull AuthCallback<Void> callback) {
        updateUserPreference("notificationsEnabled", enabled, callback);
    }

    public void updateDarkModePreference(boolean enabled, @NonNull AuthCallback<Void> callback) {
        updateUserPreference("darkModeEnabled", enabled, callback);
    }

    private void updateUserPreference(@NonNull String field, boolean enabled,
                                      @NonNull AuthCallback<Void> callback) {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.onFailure("No user is currently authenticated.");
            return;
        }
        firestore.collection(COLLECTION_USERS).document(firebaseUser.getUid())
                .update(field, enabled)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(error -> callback.onFailure(
                        error != null && error.getMessage() != null
                                ? error.getMessage() : "Failed to save preference."));
    }

    /**
     * Sends a verification email before updating the user's Firebase Auth email address.
     */
    public void requestEmailUpdate(@NonNull String newEmail, @NonNull AuthCallback<Void> callback) {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.onFailure("No user is currently authenticated.");
            return;
        }
        String trimmed = newEmail.trim();
        if (trimmed.isEmpty()) {
            callback.onFailure("Email cannot be empty.");
            return;
        }
        firebaseUser.verifyBeforeUpdateEmail(trimmed)
                .addOnSuccessListener(aVoid -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onFailure(e != null ? e.getMessage() : "Failed to request email update."));
    }

    /**
     * Tải ảnh Avatar lên Firebase Storage và lưu URL vào Firestore.
     */
    public void uploadAvatar(@NonNull android.net.Uri imageUri,
                             @NonNull AuthCallback<String> callback) {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.onFailure("No authenticated user.");
            return;
        }

        String uid = firebaseUser.getUid();
        com.google.firebase.storage.StorageReference avatarRef =
                com.google.firebase.storage.FirebaseStorage.getInstance()
                        .getReference().child("users/" + uid + "/avatar.jpg");

        avatarRef.putFile(imageUri)
                .continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        throw task.getException();
                    }
                    return avatarRef.getDownloadUrl();
                })
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult() != null) {
                        String downloadUrl = task.getResult().toString();
                        firestore.collection(COLLECTION_USERS)
                                .document(uid)
                                .update("avatarUrl", downloadUrl)
                                .addOnSuccessListener(aVoid -> callback.onSuccess(downloadUrl))
                                .addOnFailureListener(e -> callback.onFailure(e.getMessage()));
                    } else {
                        String msg = task.getException() != null ? task.getException().getMessage() : "Upload failed.";
                        callback.onFailure(msg);
                    }
                });
    }

    /**
     * Removes the user's avatar URL from Firestore and deletes the stored avatar image if present.
     */
    public void removeAvatar(@NonNull AuthCallback<Void> callback) {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.onFailure("No authenticated user.");
            return;
        }

        String uid = firebaseUser.getUid();
        firestore.collection(COLLECTION_USERS)
                .document(uid)
                .update("avatarUrl", "")
                .addOnSuccessListener(aVoid -> {
                    try {
                        StorageRepository.getInstance().deleteAvatar(uid, null);
                    } catch (Exception ignored) {
                    }
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onFailure(
                        e != null && e.getMessage() != null ? e.getMessage() : "Failed to remove avatar."));
    }

    /**
     * Realtime listener for a single user document (presence, displayName, avatarUrl).
     */
    public com.google.firebase.firestore.ListenerRegistration listenUserById(
            @NonNull String uid,
            @NonNull AuthCallback<User> callback) {
        return firestore.collection(COLLECTION_USERS)
                .document(uid)
                .addSnapshotListener((doc, error) -> {
                    if (error != null) {
                        callback.onFailure(error.getMessage());
                        return;
                    }
                    if (doc != null && doc.exists()) {
                        User user = doc.toObject(User.class);
                        if (user != null) {
                            callback.onSuccess(user);
                        }
                    }
                });
    }

    /**
     * Checks whether the current user signed in via password provider.
     */
    public boolean hasPasswordProvider() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) return false;
        for (com.google.firebase.auth.UserInfo profile : user.getProviderData()) {
            if (com.google.firebase.auth.EmailAuthProvider.PROVIDER_ID.equals(profile.getProviderId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Re-authenticates the current user with their current password and updates it to newPassword.
     */
    public void changePassword(@NonNull String currentPassword,
                               @NonNull String newPassword,
                               @NonNull AuthCallback<Void> callback) {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null || user.getEmail() == null) {
            callback.onFailure("No user is currently authenticated.");
            return;
        }

        AuthCredential credential = com.google.firebase.auth.EmailAuthProvider
                .getCredential(user.getEmail(), currentPassword);

        user.reauthenticate(credential)
                .addOnSuccessListener(aVoid -> user.updatePassword(newPassword)
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(e -> callback.onFailure(
                                e != null && e.getMessage() != null ? e.getMessage() : "Failed to update password.")))
                .addOnFailureListener(e -> {
                    if (e instanceof com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
                        callback.onFailure("Current password is incorrect");
                    } else {
                        String msg = e != null ? e.getMessage() : null;
                        callback.onFailure(msg != null && !msg.isEmpty() ? msg : "Failed to authenticate.");
                    }
                });
    }
}
