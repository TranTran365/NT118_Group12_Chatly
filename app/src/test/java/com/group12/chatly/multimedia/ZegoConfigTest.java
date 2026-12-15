package com.group12.chatly.multimedia;

import com.group12.chatly.multimedia.call.ZegoConfig;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ZegoConfigTest {
    @After public void reset() { ZegoConfig.resetToDefault(); }

    @Test public void rejectsPlaceholderOrMalformedCredentials() {
        ZegoConfig.resetToDefault();
        assertFalse(ZegoConfig.isConfigured());
        ZegoConfig.setCredentials(42L, ZegoConfig.DEFAULT_APP_SIGN);
        assertFalse(ZegoConfig.isConfigured());
        ZegoConfig.setCredentials(42L, "not-a-64-character-sign");
        assertFalse(ZegoConfig.isConfigured());
        ZegoConfig.setCredentials(42L, "1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef");
        assertTrue(ZegoConfig.isConfigured());
    }
}
