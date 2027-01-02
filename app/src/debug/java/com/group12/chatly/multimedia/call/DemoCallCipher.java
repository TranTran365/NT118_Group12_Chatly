package com.group12.chatly.multimedia.call;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Encrypts local debug-broker traffic even if another app binds the local port. */
final class DemoCallCipher {
    static final String REQUEST_AAD = "chatly-demo-request-v1";
    static final String RESPONSE_AAD = "chatly-demo-response-v1";
    private static final SecureRandom RANDOM = new SecureRandom();

    private DemoCallCipher() {}

    static byte[] keyFromHex(String hex) {
        if (hex == null || !hex.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid pairing key");
        byte[] key = new byte[32];
        for (int i = 0; i < key.length; i++) key[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        return key;
    }

    static String seal(byte[] key, String plaintext, String associatedData) throws GeneralSecurityException {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
        byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        byte[] result = Arrays.copyOf(nonce, nonce.length + encrypted.length);
        System.arraycopy(encrypted, 0, result, nonce.length, encrypted.length);
        return Base64.getEncoder().encodeToString(result);
    }

    static String open(byte[] key, String box, String associatedData) throws GeneralSecurityException {
        if (box == null || box.length() > 30000) throw new IllegalArgumentException("Invalid encrypted response");
        byte[] data = Base64.getDecoder().decode(box);
        if (data.length < 29) throw new IllegalArgumentException("Invalid encrypted response");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                new GCMParameterSpec(128, Arrays.copyOfRange(data, 0, 12)));
        cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(data, 12, data.length - 12), StandardCharsets.UTF_8);
    }
}
