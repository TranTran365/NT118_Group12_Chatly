package com.group12.chatly.multimedia.call;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.zegocloud.uikit.ZegoUIKit;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Debug-only local token service; the paired endpoint is reachable only through adb reverse. */
public final class DemoCallBootstrap {
    private static final String TAG = "DemoCallBootstrap";
    private static final String ENDPOINT = "http://127.0.0.1:8765/v1/token";
    private static final long RETRY_MS = 20000;
    private static final long REFRESH_MARGIN_MS = 5 * 60 * 1000L;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static DemoCallBootstrap instance;

    private final Application application;
    private final FirebaseAuth auth;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable retry = () -> requestToken(true);
    private String userId;
    private int session;
    private boolean inFlight;
    private boolean ownsService;
    private long ownedVersion;
    private long appId;
    private long expiresAtMillis;

    private DemoCallBootstrap(Application application, FirebaseAuth auth) {
        this.application = application;
        this.auth = auth;
        auth.addAuthStateListener(ignored -> main.post(() -> onAuthChanged(auth.getCurrentUser())));
    }

    public static void start(Application application) {
        if (instance != null || application == null) return;
        try {
            instance = new DemoCallBootstrap(application, FirebaseAuth.getInstance());
        } catch (IllegalStateException exception) {
            Log.w(TAG, "Firebase is not configured for demo calls.");
        }
    }

    public static void requestNow() {
        DemoCallBootstrap current = instance;
        if (current != null) current.main.post(() -> current.requestToken(false));
    }

    private void onAuthChanged(FirebaseUser user) {
        String nextUser = user == null ? null : user.getUid();
        if (Objects.equals(userId, nextUser)) return;
        boolean hadUser = userId != null;
        userId = nextUser;
        session++;
        inFlight = false;
        ownsService = false;
        expiresAtMillis = 0;
        main.removeCallbacks(retry);
        if (hadUser && ZegoCallHelper.isInitialized()) ZegoCallHelper.uninitZegoCallService();
        if (userId != null) requestToken(false);
    }

    private void requestToken(boolean force) {
        if (userId == null || inFlight) return;
        // A manually configured call service must never be replaced by an automatic response.
        if (!ownsService && ZegoCallHelper.isInitialized()) return;
        if (ownsService && ZegoCallHelper.getInitializationVersion() != ownedVersion) {
            ownsService = false;
            main.removeCallbacks(retry);
            return;
        }
        if (ownsService && !force && System.currentTimeMillis() < expiresAtMillis - REFRESH_MARGIN_MS) return;
        FirebaseUser current = auth.getCurrentUser();
        if (current == null || !userId.equals(current.getUid())) return;
        final int expectedSession = session;
        final String expectedUser = userId;
        final long expectedVersion = ZegoCallHelper.getInitializationVersion();
        inFlight = true;
        current.getIdToken(false).addOnSuccessListener(result -> {
            if (!isCurrent(expectedSession, expectedUser)) return;
            String firebaseToken = result.getToken();
            if (TextUtils.isEmpty(firebaseToken)) {
                requestFailed(expectedSession, expectedUser);
                return;
            }
            worker.execute(() -> {
                try {
                    TokenResponse response = fetchToken(expectedUser, firebaseToken);
                    main.post(() -> applyToken(expectedSession, expectedUser, expectedVersion, response));
                } catch (Exception exception) {
                    main.post(() -> requestFailed(expectedSession, expectedUser));
                }
            });
        }).addOnFailureListener(error -> requestFailed(expectedSession, expectedUser));
    }

    private boolean isCurrent(int expectedSession, String expectedUser) {
        FirebaseUser current = auth.getCurrentUser();
        return expectedSession == session && Objects.equals(userId, expectedUser)
                && current != null && expectedUser.equals(current.getUid());
    }

    private void requestFailed(int expectedSession, String expectedUser) {
        if (!isCurrent(expectedSession, expectedUser)) return;
        inFlight = false;
        if ((!ownsService && ZegoCallHelper.isInitialized())
                || (ownsService && ZegoCallHelper.getInitializationVersion() != ownedVersion)) return;
        main.removeCallbacks(retry);
        main.postDelayed(retry, RETRY_MS);
        Log.i(TAG, "Demo call service unavailable; will retry.");
    }

    private void applyToken(int expectedSession, String expectedUser, long expectedVersion, TokenResponse response) {
        if (!isCurrent(expectedSession, expectedUser)) return;
        inFlight = false;
        if (ZegoCallHelper.getInitializationVersion() != expectedVersion) return;
        if ((!ownsService && ZegoCallHelper.isInitialized())
                || (ownsService && expectedVersion != ownedVersion)) return;
        try {
            if (ownsService && ZegoCallHelper.isInitialized() && appId == response.appId) {
                ZegoUIKit.renewToken(response.token);
            } else {
                FirebaseUser user = auth.getCurrentUser();
                String name = user == null ? null : user.getDisplayName();
                if (TextUtils.isEmpty(name)) name = "Chatly user";
                if (!ZegoCallHelper.initWithToken(application, response.appId, response.token, expectedUser, name)) {
                    requestFailed(expectedSession, expectedUser);
                    return;
                }
                ownsService = true;
                ownedVersion = ZegoCallHelper.getInitializationVersion();
                ZegoUIKit.setTokenWillExpireListener(seconds -> main.post(() -> requestToken(true)));
            }
            appId = response.appId;
            expiresAtMillis = response.expiresAtSeconds * 1000L;
            main.removeCallbacks(retry);
            main.postDelayed(retry, Math.max(30000L, expiresAtMillis - System.currentTimeMillis() - REFRESH_MARGIN_MS));
        } catch (RuntimeException exception) {
            requestFailed(expectedSession, expectedUser);
        }
    }

    private TokenResponse fetchToken(String expectedUser, String firebaseToken) throws Exception {
        File keyFile = new File(application.getNoBackupFilesDir(), "demo-call-key");
        if (!keyFile.isFile() || keyFile.length() > 128) throw new IllegalStateException("Demo device not paired");
        String hex;
        try (InputStream input = new FileInputStream(keyFile)) {
            hex = new String(readBounded(input, 128), StandardCharsets.UTF_8).trim();
        }
        byte[] key = DemoCallCipher.keyFromHex(hex);
        byte[] random = new byte[16];
        RANDOM.nextBytes(random);
        StringBuilder idBuilder = new StringBuilder(32);
        for (byte value : random) idBuilder.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        String requestId = idBuilder.toString();
        JSONObject request = new JSONObject();
        request.put("idToken", firebaseToken);
        request.put("requestId", requestId);
        request.put("timestamp", System.currentTimeMillis() / 1000L);
        JSONObject envelope = new JSONObject();
        envelope.put("box", DemoCallCipher.seal(key, request.toString(), DemoCallCipher.REQUEST_AAD));
        byte[] bytes = envelope.toString().getBytes(StandardCharsets.UTF_8);

        HttpURLConnection connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            connection.setConnectTimeout(2000);
            connection.setReadTimeout(10000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }
            if (connection.getResponseCode() != 200) throw new IllegalStateException("Demo token request failed");
            String wire;
            try (InputStream input = connection.getInputStream()) {
                wire = new String(readBounded(input, 30000), StandardCharsets.UTF_8);
            }
            JSONObject encrypted = new JSONObject(wire);
            JSONObject response = new JSONObject(DemoCallCipher.open(key, encrypted.getString("box"), DemoCallCipher.RESPONSE_AAD));
            long receivedAppId = response.getLong("appId");
            long expires = response.getLong("expiresAt");
            String token = response.getString("token");
            long now = System.currentTimeMillis() / 1000L;
            if (!requestId.equals(response.getString("requestId"))
                    || !expectedUser.equals(response.getString("userId")) || receivedAppId <= 0
                    || expires <= now + 30 || expires > now + 86400 || !token.startsWith("04")) {
                throw new IllegalStateException("Invalid demo token response");
            }
            return new TokenResponse(receivedAppId, token, expires);
        } finally {
            connection.disconnect();
            java.util.Arrays.fill(key, (byte) 0);
        }
    }

    private static byte[] readBounded(InputStream input, int limit) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (out.size() + read > limit) throw new java.io.IOException("Response too large");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static final class TokenResponse {
        final long appId;
        final String token;
        final long expiresAtSeconds;
        TokenResponse(long appId, String token, long expiresAtSeconds) {
            this.appId = appId;
            this.token = token;
            this.expiresAtSeconds = expiresAtSeconds;
        }
    }
}
