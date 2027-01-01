package com.group12.chatly.ui.contacts;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.group12.chatly.R;
import com.group12.chatly.data.model.User;
import com.group12.chatly.data.repository.AuthCallback;
import com.group12.chatly.data.repository.AuthRepository;
import com.group12.chatly.data.repository.ChatRepository;
import com.journeyapps.barcodescanner.BarcodeView;

import java.util.Collections;

public class QrFriendActivity extends AppCompatActivity {

    public static final String EXTRA_USER_ID = "extra_qr_user_id";
    private static final String PREFIX = "chatly://user/";

    private BarcodeView barcodeView;
    private ObjectAnimator lineAnim;
    private boolean scanTab;

    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> updateCamera());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr_friend);

        String uid = AuthRepository.getInstance().getCurrentUserId();
        if (uid == null) { finish(); return; }

        barcodeView = findViewById(R.id.barcodeView);
        findViewById(R.id.btnQrBack).setOnClickListener(v -> finish());
        findViewById(R.id.tabMyCode).setOnClickListener(v -> selectTab(false, true));
        findViewById(R.id.tabScan).setOnClickListener(v -> {
            selectTab(true, true);
            if (!hasCamera()) cameraPermission.launch(Manifest.permission.CAMERA);
        });
        findViewById(R.id.btnAllowCamera).setOnClickListener(v -> {
            if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
                cameraPermission.launch(Manifest.permission.CAMERA);
            } else {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            }
        });

        View root = findViewById(R.id.rootQr);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });

        View track = findViewById(R.id.trackQr);
        track.post(() -> {
            View pill = findViewById(R.id.pillQr);
            pill.getLayoutParams().width = (track.getWidth() - track.getPaddingLeft() * 2) / 2;
            pill.requestLayout();
            selectTab(scanTab, false);
        });

        showMyCode(uid);
    }

    private void showMyCode(String uid) {
        ImageView iv = findViewById(R.id.ivQr);
        try {
            iv.setImageBitmap(makeQr(PREFIX + uid));
        } catch (WriterException e) {
            Toast.makeText(this, "Can't create QR code", Toast.LENGTH_SHORT).show();
        }
        ChatRepository.getInstance().getUserById(uid, new AuthCallback<User>() {
            @Override
            public void onSuccess(User u) {
                String name = u.getDisplayName() == null ? "" : u.getDisplayName();
                ((TextView) findViewById(R.id.tvQrName)).setText(name);
                ((TextView) findViewById(R.id.tvQrEmail)).setText(u.getEmail());
                ((TextView) findViewById(R.id.tvQrAvatar)).setText(FriendRequestsAdapter.initialsOf(name));
            }

            @Override
            public void onFailure(String error) { }
        });
    }

    private Bitmap makeQr(String content) throws WriterException {
        int size = 600;
        BitMatrix m = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size,
                Collections.singletonMap(EncodeHintType.MARGIN, 1));
        int dark = ContextCompat.getColor(this, R.color.surface_deep);
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) px[y * size + x] = m.get(x, y) ? dark : 0xFFFFFFFF;
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888);
    }

    private void selectTab(boolean scan, boolean animate) {
        scanTab = scan;
        View pill = findViewById(R.id.pillQr);
        pill.animate().translationX(scan ? pill.getLayoutParams().width : 0)
                .setDuration(animate ? 220 : 0).start();
        int on = ContextCompat.getColor(this, R.color.surface_deep);
        int off = ContextCompat.getColor(this, R.color.white);
        ((TextView) findViewById(R.id.tabMyCode)).setTextColor(scan ? off : on);
        ((TextView) findViewById(R.id.tabScan)).setTextColor(scan ? on : off);
        findViewById(R.id.panelMyCode).setVisibility(scan ? View.GONE : View.VISIBLE);
        findViewById(R.id.panelScan).setVisibility(scan ? View.VISIBLE : View.GONE);
        updateCamera();
    }

    private boolean hasCamera() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private void updateCamera() {
        boolean granted = hasCamera();
        findViewById(R.id.btnAllowCamera).setVisibility(granted ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.tvScanHint)).setText(granted
                ? "Point at a friend's Chatly code" : "Camera access is needed to scan");
        if (lineAnim != null) lineAnim.cancel();
        if (scanTab && granted) {
            barcodeView.resume();
            barcodeView.decodeSingle(result -> onScanned(result.getText()));
            float d = getResources().getDisplayMetrics().density;
            lineAnim = ObjectAnimator.ofFloat(findViewById(R.id.scanLine), "translationY",
                    24 * d, 252 * d);
            lineAnim.setDuration(1600);
            lineAnim.setRepeatCount(ObjectAnimator.INFINITE);
            lineAnim.setRepeatMode(ObjectAnimator.REVERSE);
            lineAnim.start();
        } else {
            barcodeView.pause();
        }
    }

    private void onScanned(String text) {
        String uid = text.startsWith(PREFIX) ? text.substring(PREFIX.length()) : "";
        if (!uid.matches("[A-Za-z0-9]+")) {
            ((TextView) findViewById(R.id.tvScanHint)).setText("That's not a Chatly code");
            barcodeView.postDelayed(() -> {
                if (scanTab && !isFinishing()) updateCamera();
            }, 1500);
            return;
        }
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_USER_ID, uid));
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (barcodeView != null) updateCamera();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (barcodeView != null) barcodeView.pause();
        if (lineAnim != null) lineAnim.cancel();
    }
}