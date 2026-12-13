package com.intelliflow.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

/**
 * Creates and checks login tokens.
 * Token format:  base64url("userId:expiryEpochSeconds") + "." + base64url(HMAC-SHA256(firstPart, secret))
 * It is signed, so it cannot be changed by the user, and it needs no database table.
 */
@Service
public class TokenService {

    private final byte[] secret;
    private final long ttlSeconds;

    public TokenService(@Value("${intelliflow.security.secret}") String secret,
                        @Value("${intelliflow.security.token-hours:168}") long hours) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = hours * 3600;
    }

    public String create(Long userId) {
        long expiry = Instant.now().getEpochSecond() + ttlSeconds;
        String payload = b64((userId + ":" + expiry).getBytes(StandardCharsets.UTF_8));
        return payload + "." + b64(hmac(payload));
    }

    /** Returns the user id if the token is valid and not expired, otherwise null. */
    public Long validate(String token) {
        try {
            if (token == null) return null;
            int dot = token.indexOf('.');
            if (dot <= 0) return null;
            String payload = token.substring(0, dot);
            byte[] given = Base64.getUrlDecoder().decode(token.substring(dot + 1));
            if (!MessageDigest.isEqual(given, hmac(payload))) return null;
            String[] parts = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8).split(":");
            if (parts.length != 2) return null;
            if (Long.parseLong(parts[1]) < Instant.now().getEpochSecond()) return null;
            return Long.parseLong(parts[0]);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign token", e);
        }
    }

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
