package com.group12.chatly.ui.profile;

import android.animation.ObjectAnimator;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;
import com.group12.chatly.R;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;

public class ChangePasswordActivity extends AppCompatActivity {

    private TextInputLayout tilCurrent, tilNew, tilConfirm;
    private MaterialButton btnSave;
    private boolean saving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);

        tilCurrent = findViewById(R.id.tilCurrentPassword);
        tilNew = findViewById(R.id.tilNewPassword);
        tilConfirm = findViewById(R.id.tilConfirmPassword);
        btnSave = findViewById(R.id.btnSavePassword);

        findViewById(R.id.btnChangePasswordBack).setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> submit());

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                tilCurrent.setError(null);
                refresh();
            }
        };
        tilCurrent.getEditText().addTextChangedListener(watcher);
        tilNew.getEditText().addTextChangedListener(watcher);
        tilConfirm.getEditText().addTextChangedListener(watcher);
        refresh();

        View header = findViewById(R.id.headerChangePassword);
        ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(0, bars.top, 0, 0);
            return insets;
        });

        if (savedInstanceState == null) {
            View sheet = findViewById(R.id.sheetChangePassword);
            sheet.setTranslationY(160f);
            sheet.animate().translationY(0).setDuration(350).start();
            View badge = findViewById(R.id.badgeLock);
            badge.setScaleX(0.4f);
            badge.setScaleY(0.4f);
            badge.animate().scaleX(1).scaleY(1).setStartDelay(120).setDuration(400)
                    .setInterpolator(new OvershootInterpolator()).start();
        }
    }

    private static String text(TextInputLayout til) {
        return til.getEditText().getText().toString();
    }

    private void refresh() {
        String current = text(tilCurrent), next = text(tilNew);
        boolean length = next.length() >= 8;
        boolean number = next.matches(".*\\d.*");
        boolean match = !next.isEmpty() && next.equals(text(tilConfirm));

        rule(R.id.ruleLength, length, "At least 8 characters");
        rule(R.id.ruleNumber, number, "Includes a number");
        rule(R.id.ruleMatch, match, "Passwords match");

        int score = 0;
        if (length) score++;
        if (number) score++;
        if (next.length() >= 12 || next.matches(".*[^A-Za-z0-9].*")) score++;
        int color = ContextCompat.getColor(this, score <= 1 ? R.color.register_error
                : score == 2 ? R.color.brand_accent : R.color.register_success);
        int idle = ContextCompat.getColor(this, R.color.register_divider);
        int[] bars = {R.id.bar1, R.id.bar2, R.id.bar3};
        for (int i = 0; i < bars.length; i++) {
            findViewById(bars[i]).setBackgroundTintList(ColorStateList.valueOf(i < score ? color : idle));
        }

        boolean ok = !saving && !current.isEmpty() && length && number && match && !next.equals(current);
        tilNew.setError(!next.isEmpty() && next.equals(current) ? "New password must be different" : null);
        btnSave.setEnabled(ok);
        btnSave.setAlpha(ok || saving ? 1f : 0.45f);
    }

    private void rule(int id, boolean ok, String label) {
        TextView v = findViewById(id);
        boolean was = Boolean.TRUE.equals(v.getTag());
        v.setTag(ok);
        v.setText((ok ? "✓  " : "○  ") + label);
        v.setTextColor(ContextCompat.getColor(this,
                ok ? R.color.register_success : R.color.register_text_muted));
        if (ok && !was) {
            v.setTranslationX(16f);
            v.animate().translationX(0).setInterpolator(new OvershootInterpolator()).start();
        }
    }

    private void submit() {
        saving = true;
        btnSave.setText("Updating...");
        refresh();
        AuthRepository.getInstance().changePassword(text(tilCurrent), text(tilNew), new AuthCallback<Void>() {
            @Override
            public void onSuccess(Void v) {
                btnSave.setText("Password updated ✓");
                btnSave.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(
                        ChangePasswordActivity.this, R.color.register_success)));
                btnSave.setIcon(null);
                btnSave.postDelayed(() -> finish(), 900);
            }

            @Override
            public void onFailure(String error) {
                saving = false;
                btnSave.setText("Update password");
                refresh();
                if ("Current password is incorrect".equals(error)) {
                    tilCurrent.setError(error);
                    ObjectAnimator.ofFloat(tilCurrent, "translationX",
                            0, 18, -18, 12, -12, 6, 0).setDuration(400).start();
                } else {
                    Toast.makeText(ChangePasswordActivity.this, error, Toast.LENGTH_LONG).show();
                }
            }
        });
    }
}