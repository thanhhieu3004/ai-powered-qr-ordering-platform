package com.qro.order.domain;

/**
 * Sự kiện chuyển trạng thái bàn (gọi món, thanh toán, hoàn tất, huỷ).
 */
public enum TableEvent {
    START_ORDER,
    PAY,
    COMPLETE,
    CANCEL
}
