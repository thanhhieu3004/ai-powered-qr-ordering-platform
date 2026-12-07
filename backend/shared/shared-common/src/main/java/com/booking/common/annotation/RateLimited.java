package com.booking.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Token bucket rate limit ở tầng service (bổ sung cho rate limit ở gateway).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimited {

    /** SpEL/prefix để tạo key; rỗng -> dùng tên method + principal. */
    String key() default "";

    int limit() default 10;

    long windowSeconds() default 1;
}
