package com.booking.mcp.service;

import org.springframework.stereotype.Service;

/**
 * Chính sách nhà hàng (nội dung tĩnh, trong thực tế có thể đọc từ CMS/DB).
 */
@Service
public class PolicyService {

    private static final String DEPOSIT_POLICY = """
            # Chính sách đặt cọc

            - Đặt bàn từ 8 khách trở lên cần đặt cọc **200.000đ/bàn**.
            - Đặt bàn vào ngày lễ/Tết cần đặt cọc **500.000đ/bàn**.
            - Khách đến trễ quá **15 phút** có thể mất quyền giữ bàn.
            - Huỷ trước **2 giờ** so với giờ đặt: hoàn cọc 100%.
            - Huỷ trước **1 giờ**: hoàn cọc 50%. Huỷ muộn hơn: không hoàn cọc.
            """;

    public String depositPolicy() {
        return DEPOSIT_POLICY;
    }
}
