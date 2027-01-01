package com.group12.chatly.ui.profile;

import android.Manifest;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultCaller;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.group12.chatly.R;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.multimedia.MediaPickerHelper;
import com.group12.chatly.utils.ImageCompressor;
import com.group12.chatly.utils.PermissionHelper;
import com.group12.chatly.viewmodel.ProfileViewModel;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared controller wiring the change-photo bottom sheet (gallery pick, camera capture, remove avatar)
 * with image compression and ProfileViewModel persistence.
 */
final class AvatarSheetController {

    interface Host {
        @Nullable Context getHostContext();
        @Nullable ProfileViewModel getProfileViewModel();
        @Nullable ImageView getAvatarImageView();
        @Nullable TextView getInitialsTextView();
        boolean isHostAlive();
    }

    private final Host host;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<PickVisualMediaRequest> galleryLauncher;
    private final ActivityResultLauncher<Uri> cameraLauncher;
    private final ActivityResultLauncher<String> cameraPermissionLauncher;
    private Uri pendingCameraUri;

    AvatarSheetController(@NonNull ActivityResultCaller caller, @NonNull Host host) {
        this.host = host;

        this.galleryLauncher = caller.registerForActivityResult(
                new ActivityResultContracts.PickVisualMedia(),
                uri -> {
                    if (uri != null) {
                        compressAndUpload(uri, false);
                    }
                }
        );

        this.cameraLauncher = caller.registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    Uri captured = pendingCameraUri;
                    pendingCameraUri = null;
                    if (captured == null) return;
                    if (success) {
                        compressAndUpload(captured, true);
                    } else {
                        deleteTempUri(captured);
                    }
                }
        );

        this.cameraPermissionLauncher = caller.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        launchCamera();
                    } else {
                        showToast(R.string.chat_media_camera_permission);
                    }
                }
        );
    }

    void showSheet(@NonNull LayoutInflater inflater) {
        Context context = host.getHostContext();
        if (context == null) return;

        BottomSheetDialog sheet = new BottomSheetDialog(context);
        View content = inflater.inflate(R.layout.sheet_change_photo, null, false);
        sheet.setContentView(content);

        View parent = (View) content.getParent();
        if (parent != null) {
            parent.setBackgroundColor(Color.TRANSPARENT);
        }

        content.findViewById(R.id.btn_sheet_close).setOnClickListener(v -> sheet.dismiss());
        content.findViewById(R.id.row_choose_gallery).setOnClickListener(v -> {
            sheet.dismiss();
            MediaPickerHelper.launchSingleImagePicker(galleryLauncher);
        });
        content.findViewById(R.id.row_take_photo).setOnClickListener(v -> {
            sheet.dismiss();
            openCamera();
        });
        content.findViewById(R.id.row_remove_photo).setOnClickListener(v -> {
            sheet.dismiss();
            removeAvatar();
        });
        sheet.show();
    }

    private void openCamera() {
        Context context = host.getHostContext();
        if (context == null) return;
        if (PermissionHelper.hasCameraPermission(context)) {
            launchCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        Context context = host.getHostContext();
        if (context == null) return;
        try {
            pendingCameraUri = MediaPickerHelper.createTempCameraImageUri(context);
            cameraLauncher.launch(pendingCameraUri);
        } catch (IOException | RuntimeException e) {
            if (pendingCameraUri != null) {
                deleteTempUri(pendingCameraUri);
                pendingCameraUri = null;
            }
            showToast(R.string.chat_media_camera_failed);
        }
    }

    private void compressAndUpload(@NonNull Uri sourceUri, boolean deleteSourceAfter) {
        Context context = host.getHostContext();
        if (context == null) return;
        Context appContext = context.getApplicationContext();
        showToast("Uploading avatar...");

        executor.execute(() -> {
            File compressed = null;
            Uri uploadUri = sourceUri;
            try {
                compressed = ImageCompressor.compressImage(appContext, sourceUri);
                if (compressed != null) {
                    uploadUri = Uri.fromFile(compressed);
                }
            } catch (Exception ignored) {
            }

            final File tempCompressed = compressed;
            final Uri finalUri = uploadUri;
            mainHandler.post(() -> {
                if (deleteSourceAfter) {
                    deleteTempUri(sourceUri);
                }
                ProfileViewModel vm = host.getProfileViewModel();
                if (!host.isHostAlive() || vm == null) {
                    if (tempCompressed != null) //noinspection ResultOfMethodCallIgnored
                        tempCompressed.delete();
                    return;
                }
                vm.uploadAvatar(finalUri, new AuthCallback<String>() {
                    @Override
                    public void onSuccess(String downloadUrl) {
                        if (tempCompressed != null) //noinspection ResultOfMethodCallIgnored
                            tempCompressed.delete();
                        if (!host.isHostAlive()) return;
                        showToast("Avatar updated!");
                        ImageView imgAvatar = host.getAvatarImageView();
                        TextView tvInitials = host.getInitialsTextView();
                        Context ctx = host.getHostContext();
                        if (imgAvatar != null && ctx != null) {
                            Glide.with(ctx)
                                    .load(downloadUrl)
                                    .circleCrop()
                                    .into(imgAvatar);
                            if (tvInitials != null) tvInitials.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onFailure(String errorMessage) {
                        if (tempCompressed != null) //noinspection ResultOfMethodCallIgnored
                            tempCompressed.delete();
                        if (!host.isHostAlive()) return;
                        showToast("Failed: " + errorMessage);
                    }
                });
            });
        });
    }

    private void removeAvatar() {
        ProfileViewModel vm = host.getProfileViewModel();
        if (vm == null) return;
        vm.removeAvatar(new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (!host.isHostAlive()) return;
                ImageView imgAvatar = host.getAvatarImageView();
                TextView tvInitials = host.getInitialsTextView();
                Context ctx = host.getHostContext();
                if (imgAvatar != null) {
                    if (ctx != null) Glide.with(ctx).clear(imgAvatar);
                    imgAvatar.setImageDrawable(null);
                }
                if (tvInitials != null) {
                    tvInitials.setVisibility(View.VISIBLE);
                }
                showToast("Avatar removed!");
            }

            @Override
            public void onFailure(String errorMessage) {
                if (!host.isHostAlive()) return;
                showToast("Failed: " + errorMessage);
            }
        });
    }

    private void deleteTempUri(@NonNull Uri uri) {
        Context context = host.getHostContext();
        if (context == null) return;
        try {
            context.getContentResolver().delete(uri, null, null);
        } catch (RuntimeException ignored) {
        }
    }

    private void showToast(int resId) {
        Context context = host.getHostContext();
        if (context != null && host.isHostAlive()) {
            Toast.makeText(context, resId, Toast.LENGTH_SHORT).show();
        }
    }

    private void showToast(String message) {
        Context context = host.getHostContext();
        if (context != null && host.isHostAlive()) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
        }
    }

    void shutdown() {
        executor.shutdown();
    }
}
