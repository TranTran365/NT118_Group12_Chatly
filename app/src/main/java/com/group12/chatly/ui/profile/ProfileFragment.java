package com.group12.chatly.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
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
import com.group12.chatly.multimedia.call.ZegoCallHelper;
import com.group12.chatly.ui.welcome.WelcomeActivity;
import com.group12.chatly.viewmodel.ProfileViewModel;

import java.util.Locale;

public class ProfileFragment extends Fragment {

    private static final String PREFS = "chatly_prefs";
    private static final String KEY_NOTIFICATIONS = "notifications_enabled";

    private TextView tvInitials, tvDisplayName, tvBio;
    private ImageView imgAvatar;
    private SwitchCompat swNotifications, swDarkMode;

    private ProfileViewModel profileViewModel;
    private ActivityResultLauncher<PickVisualMediaRequest> imagePickerLauncher;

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
        swNotifications.setOnCheckedChangeListener((button, checked) ->
                prefs.edit().putBoolean(KEY_NOTIFICATIONS, checked).apply());

        root.findViewById(R.id.row_notifications).setOnClickListener(v -> swNotifications.toggle());
        root.findViewById(R.id.row_dark_mode).setOnClickListener(v -> swDarkMode.toggle());
    }

    private void setupRows(View root) {
        root.findViewById(R.id.btn_change_photo).setOnClickListener(v -> showChangePhotoSheet());

        root.findViewById(R.id.row_edit_profile).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));

        root.findViewById(R.id.row_email).setOnClickListener(v -> {
            // TODO: đổi email
        });
        root.findViewById(R.id.row_phone).setOnClickListener(v -> {
            // TODO: đổi số điện thoại
        });
        root.findViewById(R.id.row_privacy).setOnClickListener(v -> {
            // TODO: mở màn Privacy & security
        });
        root.findViewById(R.id.row_logout).setOnClickListener(v -> showLogoutDialog());
        View testCalls = root.findViewById(R.id.row_test_calls);
        boolean debug = (requireContext().getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        testCalls.setVisibility(debug ? View.VISIBLE : View.GONE);
        testCalls.setOnClickListener(v -> showTestCallConfiguration());
    }

    private void showTestCallConfiguration() {
        com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, 0, padding, 0);

        TextView explanation = new TextView(requireContext());
        explanation.setText(getString(R.string.call_demo_explanation, user.getUid()));
        content.addView(explanation);
        EditText appIdInput = new EditText(requireContext());
        appIdInput.setHint(R.string.call_demo_app_id);
        appIdInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        content.addView(appIdInput);
        EditText tokenInput = new EditText(requireContext());
        tokenInput.setHint(R.string.call_demo_token);
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tokenInput.setSaveEnabled(false);
        tokenInput.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        content.addView(tokenInput);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.call_demo_title).setView(content)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.call_demo_connect, (d, which) -> {
                    String token = tokenInput.getText().toString().trim();
                    tokenInput.getText().clear();
                    long appId;
                    try {
                        appId = Long.parseLong(appIdInput.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), R.string.call_demo_invalid, Toast.LENGTH_LONG).show();
                        return;
                    }
                    String name = user.getDisplayName();
                    if (name == null || name.trim().isEmpty()) name = "Chatly user";
                    boolean initialized = ZegoCallHelper.initWithToken(requireActivity().getApplication(),
                            appId, token, user.getUid(), name);
                    Toast.makeText(requireContext(), initialized ? R.string.call_demo_connecting
                            : R.string.call_demo_invalid, Toast.LENGTH_LONG).show();
                }).create();
        dialog.setOnDismissListener(d -> tokenInput.getText().clear());
        dialog.show();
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
