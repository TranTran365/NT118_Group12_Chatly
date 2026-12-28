package com.group12.chatly.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.multimedia.MediaPickerHelper;
import com.group12.chatly.ui.welcome.WelcomeActivity;
import com.group12.chatly.utils.AppLockManager;
import com.group12.chatly.utils.PinManager;
import com.group12.chatly.viewmodel.ProfileViewModel;

import java.util.Locale;

public class ProfileFragment extends Fragment {

    private static final String PREFS = "chatly_prefs";
    private static final String KEY_NOTIFICATIONS = "notifications_enabled";
    private static final String KEY_DARK_MODE = "dark_mode_enabled";

    private TextView tvInitials, tvDisplayName, tvBio;
    private ImageView imgAvatar;
    private SwitchCompat swNotifications, swDarkMode;

    private ProfileViewModel profileViewModel;
    private ActivityResultLauncher<PickVisualMediaRequest> imagePickerLauncher;
    private boolean updatingPreferences;

    public ProfileFragment() {
        super(R.layout.fragment_profile);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        imagePickerLauncher = MediaPickerHelper.registerSingleImagePicker(this, this::uploadAvatar);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        profileViewModel = new ViewModelProvider(this).get(ProfileViewModel.class);

        tvInitials = view.findViewById(R.id.tv_initials);
        tvDisplayName = view.findViewById(R.id.tv_display_name);
        tvBio = view.findViewById(R.id.tv_bio);
        imgAvatar = view.findViewById(R.id.img_avatar);
        swNotifications = view.findViewById(R.id.sw_notifications);
        swDarkMode = view.findViewById(R.id.sw_dark_mode);

        setupInsets(view);
        setupUserObserver();
        setupPreferences(view);
        setupRows(view);

        profileViewModel.loadUserProfile();
    }

    private void setupInsets(View root) {
        View header = root.findViewById(R.id.header_profile);
        final int basePaddingTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(v.getPaddingLeft(), basePaddingTop + bars.top,
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(header);
    }

    private void setupUserObserver() {
        profileViewModel.getUserProfileState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;

            if (state.isSuccess() && state.getData() != null) {
                User user = state.getData();
                String name = (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty())
                        ? user.getDisplayName()
                        : (user.getEmail() != null ? user.getEmail() : "Chatly User");
                String bio = (user.getBio() != null && !user.getBio().trim().isEmpty())
                        ? user.getBio()
                        : "Here for good conversations.";

                tvDisplayName.setText(name);
                tvBio.setText(bio);
                tvInitials.setText(initialsOf(name));
                syncPreferenceSwitches(user);

                if (user.getAvatarUrl() != null && !user.getAvatarUrl().trim().isEmpty() && getContext() != null) {
                    Glide.with(this)
                            .load(user.getAvatarUrl())
                            .circleCrop()
                            .into(imgAvatar);
                    tvInitials.setVisibility(View.GONE);
                } else {
                    tvInitials.setVisibility(View.VISIBLE);
                }
            } else if (state.isError()) {
                tvDisplayName.setText(R.string.app_name);
                tvBio.setText(state.getErrorMessage());
                tvInitials.setText("?");
            }
        });
    }

    private void setupPreferences(View root) {
        SharedPreferences prefs = requireContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        swNotifications.setChecked(prefs.getBoolean(KEY_NOTIFICATIONS, true));
        swDarkMode.setChecked(prefs.getBoolean(KEY_DARK_MODE, false));
        swNotifications.setOnCheckedChangeListener((button, checked) -> {
            if (updatingPreferences) return;
            boolean previous = !checked;
            prefs.edit().putBoolean(KEY_NOTIFICATIONS, checked).apply();
            profileViewModel.updateNotificationPreference(checked, preferenceCallback(
                    swNotifications, previous, KEY_NOTIFICATIONS, prefs));
        });
        swDarkMode.setOnCheckedChangeListener((button, checked) -> {
            if (updatingPreferences) return;
            boolean previous = !checked;
            prefs.edit().putBoolean(KEY_DARK_MODE, checked).apply();
            applyDarkMode(checked);
            profileViewModel.updateDarkModePreference(checked, preferenceCallback(
                    swDarkMode, previous, KEY_DARK_MODE, prefs));
        });

        root.findViewById(R.id.row_notifications).setOnClickListener(v -> swNotifications.toggle());
        root.findViewById(R.id.row_dark_mode).setOnClickListener(v -> swDarkMode.toggle());
    }

    private void syncPreferenceSwitches(User user) {
        if (getContext() == null) return;
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        updatingPreferences = true;
        swNotifications.setChecked(user.isNotificationsEnabled());
        swDarkMode.setChecked(user.isDarkModeEnabled());
        updatingPreferences = false;
        prefs.edit()
                .putBoolean(KEY_NOTIFICATIONS, user.isNotificationsEnabled())
                .putBoolean(KEY_DARK_MODE, user.isDarkModeEnabled())
                .apply();
        applyDarkMode(user.isDarkModeEnabled());
    }

    private AuthCallback<Void> preferenceCallback(SwitchCompat target, boolean previous,
                                                   String key, SharedPreferences prefs) {
        return new AuthCallback<Void>() {
            @Override public void onSuccess(Void result) { }

            @Override public void onFailure(String errorMessage) {
                if (getContext() == null) return;
                prefs.edit().putBoolean(key, previous).apply();
                updatingPreferences = true;
                target.setChecked(previous);
                updatingPreferences = false;
                if (KEY_DARK_MODE.equals(key)) applyDarkMode(previous);
                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
            }
        };
    }

    private void applyDarkMode(boolean enabled) {
        AppCompatDelegate.setDefaultNightMode(enabled
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private void setupRows(View root) {
        root.findViewById(R.id.btn_change_photo).setOnClickListener(v -> showChangePhotoSheet());

        root.findViewById(R.id.row_edit_profile).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));

        root.findViewById(R.id.row_email).setOnClickListener(v -> showUpdateEmailDialog());
        root.findViewById(R.id.row_phone).setOnClickListener(v -> showUpdatePhoneDialog());
        root.findViewById(R.id.row_privacy).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PrivacySecurityActivity.class)));
        root.findViewById(R.id.row_logout).setOnClickListener(v -> showLogoutDialog());
    }

    private void showUpdateEmailDialog() {
        User current = profileViewModel.getUserProfileState().getValue() != null
                ? profileViewModel.getUserProfileState().getValue().getData() : null;
        String initial = current != null && current.getEmail() != null ? current.getEmail() : "";
        int inputType = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;

        showEditFieldDialog(R.string.profile_email, inputType, initial, newEmail -> {
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
                Toast.makeText(requireContext(), R.string.register_error_email, Toast.LENGTH_SHORT).show();
                return;
            }
            profileViewModel.requestEmailUpdate(newEmail, new AuthCallback<Void>() {
                @Override
                public void onSuccess(Void result) {
                    if (getContext() != null) {
                        Toast.makeText(requireContext(), R.string.verify_email_sent, Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(String errorMessage) {
                    if (getContext() != null) {
                        Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                    }
                }
            });
        });
    }

    private void showUpdatePhoneDialog() {
        User current = profileViewModel.getUserProfileState().getValue() != null
                ? profileViewModel.getUserProfileState().getValue().getData() : null;
        String initial = current != null && current.getPhoneNumber() != null ? current.getPhoneNumber() : "";

        showEditFieldDialog(R.string.profile_phone, android.text.InputType.TYPE_CLASS_PHONE, initial, newPhone -> {
            if (!newPhone.isEmpty() && !android.util.Patterns.PHONE.matcher(newPhone).matches()) {
                Toast.makeText(requireContext(), R.string.edit_error_phone, Toast.LENGTH_SHORT).show();
                return;
            }
            profileViewModel.updatePhoneNumber(newPhone, new AuthCallback<Void>() {
                @Override
                public void onSuccess(Void result) {
                    if (getContext() != null) {
                        Toast.makeText(requireContext(), R.string.profile_phone, Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(String errorMessage) {
                    if (getContext() != null) {
                        Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                    }
                }
            });
        });
    }

    private void showEditFieldDialog(int titleRes,
                                     int inputType,
                                     String initialValue,
                                     java.util.function.Consumer<String> onConfirm) {
        if (getContext() == null) return;
        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setInputType(inputType);
        input.setText(initialValue);

        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout container = new android.widget.FrameLayout(requireContext());
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(titleRes)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> onConfirm.accept(input.getText().toString().trim()))
                .show();
    }

    private void showChangePhotoSheet() {
        if (getContext() == null) return;
        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        View content = getLayoutInflater().inflate(R.layout.sheet_change_photo, null, false);
        sheet.setContentView(content);

        View parent = (View) content.getParent();
        if (parent != null) {
            parent.setBackgroundColor(Color.TRANSPARENT);
        }

        content.findViewById(R.id.btn_sheet_close).setOnClickListener(v -> sheet.dismiss());
        content.findViewById(R.id.row_choose_gallery).setOnClickListener(v -> {
            sheet.dismiss();
            MediaPickerHelper.launchSingleImagePicker(imagePickerLauncher);
        });
        sheet.show();
    }

    private void uploadAvatar(Uri uri) {
        if (getContext() == null) return;
        Toast.makeText(requireContext(), "Uploading avatar...", Toast.LENGTH_SHORT).show();
        profileViewModel.uploadAvatar(uri, new AuthCallback<String>() {
            @Override
            public void onSuccess(String downloadUrl) {
                if (getContext() != null) {
                    Toast.makeText(requireContext(), "Avatar updated!", Toast.LENGTH_SHORT).show();
                    if (imgAvatar != null) {
                        Glide.with(ProfileFragment.this)
                                .load(downloadUrl)
                                .circleCrop()
                                .into(imgAvatar);
                        if (tvInitials != null) tvInitials.setVisibility(View.GONE);
                    }
                }
            }

            @Override
            public void onFailure(String errorMessage) {
                if (getContext() != null) {
                    Toast.makeText(requireContext(), "Failed: " + errorMessage, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showLogoutDialog() {
        View content = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_logout, null, false);
        int inset = getResources().getDimensionPixelSize(R.dimen.profile_padding);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(content)
                .setBackground(AppCompatResources.getDrawable(requireContext(), R.drawable.bg_profile_dialog))
                .setBackgroundInsetStart(inset)
                .setBackgroundInsetEnd(inset)
                .create();

        content.findViewById(R.id.btn_logout_stay).setOnClickListener(v -> dialog.dismiss());
        content.findViewById(R.id.btn_logout_confirm).setOnClickListener(v -> {
            dialog.dismiss();
            logout();
        });
        dialog.show();
    }

    private void logout() {
        PinManager.getInstance(requireContext()).clear();
        AppLockManager.reset();
        profileViewModel.logout();

        Intent intent = new Intent(requireContext(), WelcomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private static String initialsOf(@Nullable String name) {
        if (name == null) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts[0].isEmpty()) return "?";
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.getDefault());
    }
}
