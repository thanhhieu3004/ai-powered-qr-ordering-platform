package com.booking.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Helpers cho idempotency key: sinh key, tính fingerprint payload để phát
 * hiện reuse key với body khác.
 */
public final class IdempotencyUtils {

    private IdempotencyUtils() {
    }

    public static String generateKey() {
        return UUID.randomUUID().toString();
    }

    public static String fingerprint(Object... parts) {
        StringBuilder builder = new StringBuilder();
        for (Object part : parts) {
            builder.append(part == null ? "" : part.toString()).append('|');
        }
        return sha256(builder.toString());
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(Objects.requireNonNull(value, "value").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
