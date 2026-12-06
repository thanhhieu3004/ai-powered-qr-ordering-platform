package com.booking.common.exception;

import com.booking.common.dto.ErrorCode;

/**
 * Exception cho lỗi nghiệp vụ, mang theo {@link ErrorCode}.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode code;
    private final transient Object[] args;

    public BusinessException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public BusinessException(ErrorCode code, String message, Object[] args) {
        super(message);
        this.code = code;
        this.args = args;
    }

    public ErrorCode getCode() {
        return code;
    }

    public Object[] getArgs() {
        return args;
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(ErrorCode.NOT_FOUND, message);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(ErrorCode.CONFLICT, message);
    }

    public static BusinessException badRequest(String message) {
        return new BusinessException(ErrorCode.BAD_REQUEST, message);
    }

    public static BusinessException lockConflict(String message) {
        return new BusinessException(ErrorCode.LOCK_CONFLICT, message);
    }

    public static BusinessException idempotencyConflict(String message) {
        return new BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT, message);
    }
}
