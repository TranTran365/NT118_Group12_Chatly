package com.group12.chatly.multimedia.call;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;

import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Opt in only with Firebase Auth Emulator and testing/fake-broker.cjs. */
@RunWith(AndroidJUnit4.class)
public class DemoCallAuthTest {
    @Test public void authSessionAutomaticallyInitializesAndRenews() throws Exception {
        Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("chatlyDemoAuth")));
        assertTrue(readStats().getBoolean("testOnly"));
        FirebaseAuth auth = FirebaseAuth.getInstance();
        // The test must never create users in a real Firebase project.
        auth.useEmulator("127.0.0.1", 9099);
        try {
            Tasks.await(auth.signInAnonymously(), 20, TimeUnit.SECONDS);
            long deadline = System.currentTimeMillis() + 30000;
            while (!ZegoCallHelper.isInitialized() && System.currentTimeMillis() < deadline) Thread.sleep(250);
            assertTrue("Demo call service was not initialized after emulator sign-in", ZegoCallHelper.isInitialized());
            assertTrue(readStats().getInt("count") >= 1);

            // The fixture uses a 65-second token, so the debug refresh timer requests a new one after 30 seconds.
            deadline = System.currentTimeMillis() + 45000;
            while (readStats().getInt("count") < 2 && System.currentTimeMillis() < deadline) Thread.sleep(500);
            assertTrue("A replacement token was not requested", readStats().getInt("count") >= 2);
        } finally {
            auth.signOut();
        }
        long deadline = System.currentTimeMillis() + 5000;
        while (ZegoCallHelper.isInitialized() && System.currentTimeMillis() < deadline) Thread.sleep(100);
        assertFalse("Call service remained initialized after sign-out", ZegoCallHelper.isInitialized());
    }

    private static JSONObject readStats() throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:8766/stats").openConnection();
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        try (InputStream input = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] bytes = new byte[256];
            int read;
            while ((read = input.read(bytes)) != -1) out.write(bytes, 0, read);
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } finally { connection.disconnect(); }
    }
}
