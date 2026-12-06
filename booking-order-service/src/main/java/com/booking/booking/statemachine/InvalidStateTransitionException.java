package com.booking.booking.statemachine;

import com.booking.common.dto.ErrorCode;
import com.booking.common.exception.BusinessException;

/**
 * Lỗi khi thực hiện một chuyển trạng thái không hợp lệ (map sang HTTP 409).
 */
public class InvalidStateTransitionException extends BusinessException {

    public InvalidStateTransitionException(String machine, Object from, Object event) {
        super(ErrorCode.CONFLICT,
                "Không thể thực hiện '%s' khi '%s' đang ở trạng thái %s".formatted(event, machine, from));
    }
}
