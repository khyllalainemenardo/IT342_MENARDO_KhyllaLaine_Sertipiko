package edu.cit.sertipiko.security;

import edu.cit.sertipiko.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-256-GCM encryption for secrets stored in the database (Google Drive refresh tokens).
 * The key comes from GOOGLE_TOKEN_ENCRYPTION_KEY (base64, 32 bytes); if it is not set, it is
 * derived from the Google client secret so tokens are never stored in plain text.
 */
@Component
public class TokenCipher {

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final AppProperties appProperties;
    private final SecureRandom random = new SecureRandom();

    public TokenCipher(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String encrypt(String plain) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt token", e);
        }
    }

    public String decrypt(String stored) {
        try {
            byte[] all = Base64.getDecoder().decode(stored);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
            return new String(cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Could not decrypt token; was the encryption key changed?", e);
        }
    }

    private SecretKeySpec key() throws GeneralSecurityException {
        AppProperties.Google google = appProperties.google();
        if (google != null && StringUtils.hasText(google.tokenEncryptionKey())) {
            byte[] raw = Base64.getDecoder().decode(google.tokenEncryptionKey().trim());
            if (raw.length != 32) {
                throw new GeneralSecurityException("GOOGLE_TOKEN_ENCRYPTION_KEY must be 32 bytes (base64).");
            }
            return new SecretKeySpec(raw, "AES");
        }
        String secret = google == null ? null : google.clientSecret();
        if (!StringUtils.hasText(secret)) {
            throw new GeneralSecurityException("No encryption key configured.");
        }
        byte[] derived = MessageDigest.getInstance("SHA-256")
                .digest(("sertipiko-drive-token:" + secret).getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(derived, "AES");
    }
}
