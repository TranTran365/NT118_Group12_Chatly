package com.group12.chatly.multimedia.call;

import org.junit.Test;

import java.security.GeneralSecurityException;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class DemoCallCipherTest {
    private static final String KEY = "0000000000000000000000000000000000000000000000000000000000000000";
    private static final String NODE_FIXTURE = "AAECAwQFBgcICQoL8+leN3OO7p6nWmjHnmu/eDgVhf7a8ODbpqWQbv9af02RzAPdw2w9QIRG111fIjDMuA==";

    @Test public void decryptsNodeBrokerFixture() throws Exception {
        assertEquals("{\"message\":\"chatly-demo-interop\"}", DemoCallCipher.open(
                DemoCallCipher.keyFromHex(KEY), NODE_FIXTURE, DemoCallCipher.REQUEST_AAD));
    }

    @Test public void rejectsTamperingAndWrongDirection() throws Exception {
        byte[] key = DemoCallCipher.keyFromHex(KEY);
        String encrypted = DemoCallCipher.seal(key, "hello", DemoCallCipher.REQUEST_AAD);
        assertEquals("hello", DemoCallCipher.open(key, encrypted, DemoCallCipher.REQUEST_AAD));
        assertThrows(GeneralSecurityException.class,
                () -> DemoCallCipher.open(key, encrypted, DemoCallCipher.RESPONSE_AAD));
        byte[] modified = Base64.getDecoder().decode(encrypted);
        modified[15] ^= 1;
        assertThrows(GeneralSecurityException.class, () -> DemoCallCipher.open(key,
                Base64.getEncoder().encodeToString(modified), DemoCallCipher.REQUEST_AAD));
        assertThrows(IllegalArgumentException.class, () -> DemoCallCipher.keyFromHex("wrong"));
    }
}
