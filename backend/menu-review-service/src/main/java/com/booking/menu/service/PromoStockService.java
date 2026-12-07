package com.booking.menu.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Trừ suất khuyến mãi atomic bằng Lua script trên Redis.
 *
 * <p>Redis đảm bảo script chạy đơn luồng nên nhiều booking-order instance đồng thời
 * cũng không thể trừ quá số suất còn lại (không race condition).</p>
 */
@Service
public class PromoStockService {

    private static final RedisScript<Long> DECREMENT_SCRIPT =
            RedisScript.of(new ClassPathResource("scripts/promo_stock.lua"), Long.class);

    private final StringRedisTemplate redis;

    public PromoStockService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * Khởi tạo suất khuyến mãi cho món (không ghi đè giá trị đang dùng).
     */
    public void initialize(String dishId, int quantity) {
        redis.opsForValue().setIfAbsent(key(dishId), String.valueOf(quantity));
    }

    /**
     * Trừ suất khuyến mãi.
     *
     * @return số suất còn lại (>=0), hoặc -1 nếu không đủ, -2 nếu chưa khởi tạo
     */
    public long tryDecrement(String dishId, int quantity) {
        Long result = redis.execute(DECREMENT_SCRIPT, List.of(key(dishId)), String.valueOf(quantity));
        return result == null ? -2 : result;
    }

    public void setStock(String dishId, int quantity) {
        redis.opsForValue().set(key(dishId), String.valueOf(quantity));
    }

    /**
     * Đọc nhanh suất khuyến mãi hiện tại (không trừ).
     *
     * @return số suất, hoặc -1 nếu chưa khởi tạo
     */
    public long tryPeek(String dishId) {
        String value = redis.opsForValue().get(key(dishId));
        return value == null ? -1 : Long.parseLong(value);
    }

    private String key(String dishId) {
        return "promo:stock:" + dishId;
    }
}
