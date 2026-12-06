package com.booking.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Đánh dấu endpoint cần idempotency (chống double-submit).
 * Key đọc từ header (mặc định {@code Idempotency-Key}).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {

    /** Tên header chứa idempotency key. */
    String key() default "Idempotency-Key";

    /** TTL lưu key (giây). */
    long ttlSeconds() default 86400;

    /** Nếu cùng key nhưng payload khác -> trả 409. */
    boolean rejectOnMismatch() default true;
}
