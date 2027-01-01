package com.group12.chatly.ui.chat;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.group12.chatly.R;
import com.group12.chatly.data.model.Message;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.ChatRepository;
import com.group12.chatly.data.repository.StorageCallback;
import com.group12.chatly.data.repository.StorageRepository;
import com.group12.chatly.multimedia.MediaPickerHelper;
import com.group12.chatly.multimedia.MediaTypes;
import com.group12.chatly.multimedia.location.LocationHelper;
import com.group12.chatly.multimedia.voice.VoicePlayerManager;
import com.group12.chatly.multimedia.voice.VoiceRecorderManager;
import com.group12.chatly.ui.media.LocationViewerActivity;
import com.group12.chatly.ui.media.MediaViewerActivity;
import com.group12.chatly.utils.FileUtils;
import com.group12.chatly.utils.ImageCompressor;
import com.group12.chatly.utils.PermissionHelper;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Connects the chat attachment controls to the existing media and message repositories. */
final class ChatMediaController {
    private static final String STATE_CAMERA_URI = "chat_camera_uri";
    private static final long MAX_UPLOAD_BYTES = 50L * 1024 * 1024;

    private final ChatActivity activity;
    private final String chatId;
    private final String senderId;
    private final String receiverId;
    private String senderName = "";
    private String senderAvatar = "";
    private final ChatRepository chatRepository;
    private final StorageRepository storageRepository;
    private final MessageAdapter adapter;
    private final ExecutorService mediaExecutor = Executors.newSingleThreadExecutor();
    private final VoiceRecorderManager recorder = new VoiceRecorderManager();
    private final VoicePlayerManager player = VoicePlayerManager.getInstance();
    private final View recordingCard;
    private final TextView recordingTimer;

    private final ActivityResultLauncher<PickVisualMediaRequest> galleryPicker;
    private final ActivityResultLauncher<String[]> filePicker;
    private final ActivityResultLauncher<Uri> cameraCapture;
    private final ActivityResultLauncher<String> cameraPermission;
    private final ActivityResultLauncher<String> audioPermission;
    private final ActivityResultLauncher<String[]> locationPermission;
    private Uri pendingCameraUri;

    ChatMediaController(ChatActivity activity, Bundle savedState, String chatId, String senderId,
                        String receiverId, ChatRepository chatRepository, MessageAdapter adapter) {
        this.activity = activity;
        this.chatId = chatId;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.chatRepository = chatRepository;
        this.storageRepository = StorageRepository.getInstance();
        this.adapter = adapter;
        this.recordingCard = activity.findViewById(R.id.layoutVoiceLockedCard);
        this.recordingTimer = activity.findViewById(R.id.tvLockedTimer);
        if (savedState != null && savedState.getString(STATE_CAMERA_URI) != null) {
            pendingCameraUri = Uri.parse(savedState.getString(STATE_CAMERA_URI));
        }

        galleryPicker = MediaPickerHelper.registerMultipleMediaPicker(activity, 10, uris -> {
            for (Uri uri : uris) prepareUpload(uri, null, false, false);
        });
        filePicker = activity.registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) {
                boolean persisted = false;
                // The document provider can revoke temporary access when the activity is recreated.
                try {
                    activity.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    persisted = true;
                } catch (SecurityException ignored) {
                    // Some providers offer only temporary access; upload it immediately.
                }
                prepareUpload(uri, Message.TYPE_FILE, false, persisted);
            }
        });
        cameraCapture = activity.registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            Uri captured = pendingCameraUri;
            pendingCameraUri = null;
            if (captured == null) return;
            if (success) prepareUpload(captured, Message.TYPE_IMAGE, true, false);
            else deleteCameraFile(captured);
        });
        cameraPermission = activity.registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) launchCamera();
            else showMessage(R.string.chat_media_camera_permission);
        });
        audioPermission = activity.registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) startRecording();
            else showMessage(R.string.chat_media_audio_permission);
        });
        locationPermission = activity.registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), ignored -> {
            if (PermissionHelper.hasLocationPermissions(activity)) requestLocation();
            else showMessage(R.string.chat_media_location_permission);
        });

        activity.findViewById(R.id.btnCamera).setOnClickListener(v -> openCamera());
        activity.findViewById(R.id.btnMic).setOnClickListener(v -> openRecorder());
        activity.findViewById(R.id.btnLockedPause).setVisibility(View.GONE);
        activity.findViewById(R.id.btnLockedCancel).setOnClickListener(v -> recorder.cancelRecording());
        activity.findViewById(R.id.btnLockedSend).setOnClickListener(v -> recorder.stopRecording());
        setupRecorder();
    }

    void onAttachmentOption(AttachmentBottomSheet.Option option) {
        switch (option) {
            case GALLERY:
                MediaPickerHelper.launchMultipleMediaPicker(galleryPicker);
                break;
            case CAMERA:
                openCamera();
                break;
            case FILE:
                filePicker.launch(new String[]{"*/*"});
                break;
            case LOCATION:
                if (PermissionHelper.hasLocationPermissions(activity)) requestLocation();
                else locationPermission.launch(PermissionHelper.LOCATION_PERMISSIONS);
                break;
            case VOICE:
                openRecorder();
                break;
        }
    }

    void onMediaClick(Message message) {
        String type = message.getType();
        if (Message.TYPE_VOICE.equals(type)) {
            playVoice(message);
        } else if (Message.TYPE_LOCATION.equals(type)) {
            openLocation(message);
        } else if (Message.TYPE_FILE.equals(type)) {
            openFile(message.getContent());
        } else if (Message.TYPE_IMAGE.equals(type) || Message.TYPE_VIDEO.equals(type)) {
            Intent intent = new Intent(activity, MediaViewerActivity.class);
            intent.putExtra(MediaViewerActivity.EXTRA_MEDIA_URL, message.getContent());
            intent.putExtra(MediaViewerActivity.EXTRA_MEDIA_TYPE, type);
            intent.putExtra(MediaViewerActivity.EXTRA_MEDIA_TITLE,
                    message.getCaption() != null ? message.getCaption() : activity.getString(R.string.chat_media_title));
            activity.startActivity(intent);
        }
    }

    private void openCamera() {
        if (PermissionHelper.hasCameraPermission(activity)) launchCamera();
        else cameraPermission.launch(Manifest.permission.CAMERA);
    }

    private void launchCamera() {
        try {
            pendingCameraUri = MediaPickerHelper.createTempCameraImageUri(activity);
            cameraCapture.launch(pendingCameraUri);
        } catch (IOException | RuntimeException e) {
            if (pendingCameraUri != null) deleteCameraFile(pendingCameraUri);
            pendingCameraUri = null;
            showMessage(R.string.chat_media_camera_failed);
        }
    }

    private void deleteCameraFile(Uri uri) {
        try {
            activity.getContentResolver().delete(uri, null, null);
        } catch (RuntimeException ignored) {
        }
    }

    private void prepareUpload(Uri uri, String forcedType, boolean cameraFile, boolean persisted) {
        showMessage(R.string.chat_media_upload_started);
        mediaExecutor.execute(() -> {
            File compressed = null;
            boolean uploadScheduled = false;
            try {
                FileUtils.FileMetaData metadata = FileUtils.getFileMetaData(activity.getApplicationContext(), uri);
                String mimeType = metadata.getMimeType();
                String type = forcedType != null ? forcedType : MediaTypes.typeForMime(mimeType);
                if (type == null) {
                    postMessage(R.string.chat_media_unsupported);
                    return;
                }
                if (metadata.getFileSize() >= MAX_UPLOAD_BYTES) {
                    postMessage(R.string.chat_media_too_large);
                    return;
                }

                Uri uploadUri = uri;
                String fileName = metadata.getFileName();
                long size = metadata.getFileSize();
                if (Message.TYPE_IMAGE.equals(type)) {
                    compressed = ImageCompressor.compressImage(activity.getApplicationContext(), uri);
                    if (compressed == null) {
                        postMessage(R.string.chat_media_image_failed);
                        return;
                    }
                    uploadUri = Uri.fromFile(compressed);
                    fileName = "image.jpg";
                    size = compressed.length();
                    mimeType = "image/jpeg";
                }
                Map<String, Object> meta = new HashMap<>();
                meta.put("fileName", fileName);
                meta.put("fileSize", size);
                meta.put("mimeType", mimeType);
                if (metadata.getDurationMs() > 0) meta.put("duration", metadata.getDurationMs() / 1000);
                File temporaryFile = compressed;
                Uri finalUploadUri = uploadUri;
                Uri persistedUri = persisted ? uri : null;
                activity.runOnUiThread(() -> upload(finalUploadUri, type, meta, temporaryFile, persistedUri));
                compressed = null; // upload callback owns the compressed file now
                uploadScheduled = true;
            } catch (RuntimeException e) {
                postMessage(R.string.chat_media_upload_failed);
            } finally {
                if (compressed != null) compressed.delete();
                if (cameraFile) deleteCameraFile(uri);
                if (persisted && !uploadScheduled) releaseDocumentPermission(uri);
            }
        });
    }

    private void upload(Uri uri, String type, Map<String, Object> metadata, File temporaryFile, Uri persistedUri) {
        StorageCallback<String> callback = new StorageCallback<String>() {
            @Override public void onProgress(int percentage) { }
            @Override public void onSuccess(String url) {
                if (temporaryFile != null) temporaryFile.delete();
                if (persistedUri != null) releaseDocumentPermission(persistedUri);
                Message message = newMessage(type, url, metadata);
                sendUploadedMessage(message);
            }
            @Override public void onFailure(String error) {
                android.util.Log.e("ChatMedia", "upload failed: " + error);
                if (!isActive()) {
                    discardUpload(temporaryFile, persistedUri);
                    return;
                }
                AtomicBoolean retrying = new AtomicBoolean(false);
                AlertDialog retryDialog = new AlertDialog.Builder(activity)
                        .setMessage(R.string.chat_media_upload_failed)
                        .setPositiveButton(R.string.chat_media_retry, (dialog, which) -> {
                            retrying.set(true);
                            upload(uri, type, metadata, temporaryFile, persistedUri);
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .create();
                retryDialog.setOnDismissListener(dialog -> {
                    if (!retrying.get()) discardUpload(temporaryFile, persistedUri);
                });
                retryDialog.show();
            }
        };
        if (Message.TYPE_VOICE.equals(type)) storageRepository.uploadVoiceMessage(chatId, uri, callback);
        else storageRepository.uploadChatMedia(chatId, uri, type, String.valueOf(metadata.get("fileName")), callback);
    }

    private void sendUploadedMessage(Message message) {
        chatRepository.sendChatMessage(chatId, message, new AuthCallback<Void>() {
            @Override public void onSuccess(Void unused) { showMessage(R.string.chat_media_sent); }
            @Override public void onFailure(String error) {
                if (!isActive()) {
                    storageRepository.deleteFileByUrl(message.getContent(), null);
                    return;
                }
                AtomicBoolean retrying = new AtomicBoolean(false);
                AlertDialog dialog = new AlertDialog.Builder(activity)
                        .setMessage(R.string.chat_media_send_failed)
                        .setPositiveButton(R.string.chat_media_retry, (d, which) -> {
                            retrying.set(true);
                            sendUploadedMessage(message);
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .create();
                dialog.setOnDismissListener(d -> {
                    if (!retrying.get()) {
                        storageRepository.deleteFileByUrl(message.getContent(), null);
                    }
                });
                dialog.show();
            }
        });
    }

    void setSenderProfile(String name, String avatar) {
        this.senderName = name != null ? name : "";
        this.senderAvatar = avatar != null ? avatar : "";
    }

    private void discardUpload(File temporaryFile, Uri persistedUri) {
        if (temporaryFile != null) temporaryFile.delete();
        if (persistedUri != null) releaseDocumentPermission(persistedUri);
    }

    private void releaseDocumentPermission(Uri uri) {
        try {
            activity.getContentResolver().releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
        }
    }

    private Message newMessage(String type, String content, Map<String, Object> metadata) {
        Message msg = Message.newAttachment(chatId, senderId, receiverId, type, content, metadata);
        msg.setSenderName(senderName);
        msg.setSenderAvatar(senderAvatar);
        return msg;
    }

    private void openRecorder() {
        if (PermissionHelper.hasAudioPermission(activity)) startRecording();
        else audioPermission.launch(Manifest.permission.RECORD_AUDIO);
    }

    private void startRecording() {
        if (!recorder.isRecording()) recorder.startRecording(activity);
    }

    private void setupRecorder() {
        recorder.setRecordListener(new VoiceRecorderManager.RecordListener() {
            @Override public void onRecordStart() {
                recordingTimer.setText("0:00");
                recordingCard.setVisibility(View.VISIBLE);
            }
            @Override public void onRecordTick(long elapsedMs, int amplitude) {
                long seconds = elapsedMs / 1000;
                recordingTimer.setText(String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60));
            }
            @Override public void onRecordCompleted(String path, long durationMs) {
                recordingCard.setVisibility(View.GONE);
                File file = new File(path);
                Map<String, Object> meta = new HashMap<>();
                meta.put("duration", Math.max(1, durationMs / 1000));
                meta.put("fileName", file.getName());
                meta.put("fileSize", file.length());
                meta.put("mimeType", "audio/mp4");
                showMessage(R.string.chat_media_upload_started);
                upload(Uri.fromFile(file), Message.TYPE_VOICE, meta, file, null);
            }
            @Override public void onRecordCanceled(String reason) {
                recordingCard.setVisibility(View.GONE);
                showMessage("Too short".equals(reason) ? R.string.recording_too_short : R.string.recording_canceled);
            }
            @Override public void onRecordError(String error) {
                recordingCard.setVisibility(View.GONE);
                showMessage(R.string.chat_media_record_failed);
            }
        });
    }

    private void playVoice(Message message) {
        if (TextUtils.isEmpty(message.getContent())) return;
        player.playAudio(message.getContent(), new VoicePlayerManager.PlaybackListener() {
            @Override public void onPlayStart(int total) { adapter.setPlayingVoice(message.getContent()); }
            @Override public void onPlayProgress(int position, int total) { }
            @Override public void onPlayPause() { adapter.setPlayingVoice(null); }
            @Override public void onPlayResume() { adapter.setPlayingVoice(message.getContent()); }
            @Override public void onPlayCompleted() { adapter.setPlayingVoice(null); }
            @Override public void onPlayError(String error) {
                adapter.setPlayingVoice(null);
                showMessage(R.string.chat_media_play_failed);
            }
        });
    }

    private void requestLocation() {
        if (!LocationHelper.isGpsEnabled(activity)) {
            new AlertDialog.Builder(activity).setMessage(R.string.gps_disabled_prompt)
                    .setPositiveButton(R.string.settings, (dialog, which) -> LocationHelper.openLocationSettings(activity))
                    .setNegativeButton(R.string.cancel, null).show();
            return;
        }
        showMessage(R.string.chat_media_location_fetching);
        new LocationHelper(activity).getCurrentLocation(new LocationHelper.LocationCallback() {
            @Override public void onLocationSuccess(double latitude, double longitude, float accuracy) {
                if (!isActive()) return;
                String coordinates = String.format(Locale.US, "%.6f, %.6f", latitude, longitude);
                new AlertDialog.Builder(activity)
                        .setTitle(R.string.chat_media_location_confirm_title)
                        .setMessage(activity.getString(R.string.chat_media_location_confirm, coordinates, Math.round(accuracy)))
                        .setPositiveButton(R.string.chat_media_location_send, (dialog, which) -> {
                            Map<String, Object> meta = new HashMap<>();
                            meta.put("latitude", latitude);
                            meta.put("longitude", longitude);
                            meta.put("accuracy", (double) accuracy);
                            meta.put("address", coordinates);
                            chatRepository.sendChatMessage(chatId,
                                    newMessage(Message.TYPE_LOCATION, coordinates, meta), new AuthCallback<Void>() {
                                        @Override public void onSuccess(Void unused) { showMessage(R.string.chat_media_sent); }
                                        @Override public void onFailure(String error) { showMessage(R.string.chat_media_send_failed); }
                                    });
                        }).setNegativeButton(R.string.cancel, null).show();
            }
            @Override public void onLocationError(String error) { showMessage(R.string.chat_media_location_failed); }
        });
    }

    private void openLocation(Message message) {
        Map<String, Object> meta = message.getFileMetaData();
        Object lat = meta == null ? null : meta.get("latitude");
        Object lng = meta == null ? null : meta.get("longitude");
        if (!(lat instanceof Number) || !(lng instanceof Number)) {
            showMessage(R.string.chat_media_location_failed);
            return;
        }
        double latitude = ((Number) lat).doubleValue();
        double longitude = ((Number) lng).doubleValue();
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
            showMessage(R.string.chat_media_location_failed);
            return;
        }
        String mapsKey = activity.getString(R.string.google_maps_key);
        if (mapsKey.isEmpty() || mapsKey.startsWith("YOUR_")) {
            try {
                LocationHelper.openNavigationIntent(activity, latitude, longitude, message.getCaption());
            } catch (ActivityNotFoundException e) {
                showMessage(R.string.chat_media_no_app);
            }
        } else {
            Intent intent = new Intent(activity, LocationViewerActivity.class);
            intent.putExtra(LocationViewerActivity.EXTRA_LATITUDE, latitude);
            intent.putExtra(LocationViewerActivity.EXTRA_LONGITUDE, longitude);
            intent.putExtra(LocationViewerActivity.EXTRA_TITLE, message.getCaption());
            activity.startActivity(intent);
        }
    }

    private void openFile(String url) {
        if (TextUtils.isEmpty(url)) return;
        Uri uri = Uri.parse(url);
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            showMessage(R.string.chat_media_no_app);
            return;
        }
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            showMessage(R.string.chat_media_no_app);
        }
    }

    void saveState(Bundle outState) {
        if (pendingCameraUri != null) outState.putString(STATE_CAMERA_URI, pendingCameraUri.toString());
    }

    boolean cancelRecording() {
        if (!recorder.isRecording()) return false;
        recorder.cancelRecording();
        return true;
    }

    void onStop() {
        cancelRecording();
        player.stopAudio();
        adapter.setPlayingVoice(null);
    }

    void onDestroy() {
        mediaExecutor.shutdown();
    }

    private boolean isActive() {
        return !activity.isFinishing() && !activity.isDestroyed();
    }

    private void postMessage(int resId) {
        activity.runOnUiThread(() -> showMessage(resId));
    }

    private void showMessage(int resId) {
        if (isActive()) Toast.makeText(activity, resId, Toast.LENGTH_SHORT).show();
    }
}
