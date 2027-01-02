package com.group12.chatly.multimedia.call;

import android.content.Context;
import android.security.NetworkSecurityPolicy;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Optional: run only with a paired debug device and the local demo broker running. */
@RunWith(AndroidJUnit4.class)
public class DemoCallTransportTest {
    @Test public void pairedDeviceCanSendEncryptedRequestOverLoopbackOnly() throws Exception {
        Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("chatlyDemoTransport")));
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue(NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted("127.0.0.1"));
        assertFalse(NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted("example.com"));

        File keyFile = new File(app.getNoBackupFilesDir(), "demo-call-key");
        byte[] text = new byte[(int) keyFile.length()];
        try (FileInputStream input = new FileInputStream(keyFile)) {
            int offset = 0;
            while (offset < text.length) {
                int count = input.read(text, offset, text.length - offset);
                if (count < 0) break;
                offset += count;
            }
            assertEquals(text.length, offset);
        }
        Class<?> codec = app.getClassLoader().loadClass("com.group12.chatly.multimedia.call.DemoCallCipher");
        Method readKey = codec.getDeclaredMethod("keyFromHex", String.class);
        Method seal = codec.getDeclaredMethod("seal", byte[].class, String.class, String.class);
        readKey.setAccessible(true);
        seal.setAccessible(true);
        byte[] key = (byte[]) readKey.invoke(null, new String(text, StandardCharsets.UTF_8).trim());
        byte[] random = new byte[16];
        new SecureRandom().nextBytes(random);
        StringBuilder requestId = new StringBuilder();
        for (byte value : random) requestId.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        JSONObject request = new JSONObject().put("idToken", "invalid-test-token")
                .put("requestId", requestId.toString()).put("timestamp", System.currentTimeMillis() / 1000L);
        String box = (String) seal.invoke(null, key, request.toString(), "chatly-demo-request-v1");
        byte[] body = new JSONObject().put("box", box).toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:8765/v1/token").openConnection();
        try {
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(10000);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            try (OutputStream output = connection.getOutputStream()) { output.write(body); }
            // 401 means the broker decrypted the request and rejected its intentionally invalid Firebase ID token.
            assertEquals(401, connection.getResponseCode());
        } finally {
            connection.disconnect();
            java.util.Arrays.fill(key, (byte) 0);
        }
    }
}
