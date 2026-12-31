package com.group12.chatly.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputLayout;
import com.group12.chatly.R;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;

public class ChangePasswordActivity extends AppCompatActivity {

    private TextInputLayout tilCurrent, tilNew, tilConfirm;
    private View btnSave;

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

        View header = findViewById(R.id.headerChangePassword);
        int top = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(v.getPaddingLeft(), top + bars.top, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
    }

    private static String text(TextInputLayout til) {
        return til.getEditText().getText().toString();
    }

    private void submit() {
        String current = text(tilCurrent), next = text(tilNew), confirm = text(tilConfirm);
        tilCurrent.setError(null);
        tilNew.setError(null);
        tilConfirm.setError(null);

        if (current.isEmpty()) {
            tilCurrent.setError("Please enter your current password");
        } else if (next.length() < 8 || !next.matches(".*\\d.*")) {
            tilNew.setError(getString(R.string.register_error_password));
        } else if (next.equals(current)) {
            tilNew.setError("New password must be different");
        } else if (!next.equals(confirm)) {
            tilConfirm.setError("Passwords don't match");
        } else {
            btnSave.setEnabled(false);
            AuthRepository.getInstance().changePassword(current, next, new AuthCallback<Void>() {
                @Override
                public void onSuccess(Void v) {
                    Toast.makeText(getApplicationContext(), "Password updated", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onFailure(String error) {
                    btnSave.setEnabled(true);
                    Toast.makeText(ChangePasswordActivity.this, error, Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}