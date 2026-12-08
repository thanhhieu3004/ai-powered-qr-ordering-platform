package com.booking.booking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Booking-Order Service: lõi nghiệp vụ bàn (QR) + gọi món.
 *
 * <ul>
 *   <li>State machine cho trạng thái bàn và đơn</li>
 *   <li>Redisson distributed lock khi tạo đơn / thêm món</li>
 *   <li>Transactional Outbox -&gt; Kafka (đảm bảo không mất event)</li>
 *   <li>gRPC client gọi menu-review-service để check giá + tồn kho</li>
 *   <li>SSE stream trạng thái bàn/đơn realtime</li>
 * </ul>
 */
@SpringBootApplication(scanBasePackages = {"com.booking.booking", "com.booking.common"})
@EnableScheduling
public class BookingOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(BookingOrderApplication.class, args);
    }
}
