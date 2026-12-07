package com.booking.payment.payment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Tiện ích ký HMAC (VNPay dùng SHA-512, MoMo dùng SHA-256).
 */
public final class HmacUtils {

    private HmacUtils() {
    }

    public static String hmacSha512Hex(String key, String data) {
        return hmac("HmacSHA512", key, data);
    }

    public static String hmacSha256Hex(String key, String data) {
        return hmac("HmacSHA256", key, data);
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private static String hmac(String algorithm, String key, String data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), algorithm));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tạo HMAC " + algorithm, e);
        }
    }
}
