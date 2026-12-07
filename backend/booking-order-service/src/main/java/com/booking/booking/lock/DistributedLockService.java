package com.booking.booking.lock;

import com.booking.common.exception.BusinessException;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Khoá phân tán theo tài nguyên (bàn / đơn) bằng Redisson.
 *
 * <p>Dùng {@code tryLock} có thời gian chờ + lease time (TTL) để tránh deadlock khi
 * instance giữ khoá bị chết. Các thao tác nhạy cảm (RESERVE, CHECK_IN, CREATE_ORDER)
 * được bao ngoài transaction để không giữ khoá lâu hơn cần thiết.</p>
 */
@Component
public class DistributedLockService {

    private static final Duration DEFAULT_WAIT = Duration.ofSeconds(3);
    private static final Duration DEFAULT_LEASE = Duration.ofSeconds(10);

    private final RedissonClient redisson;

    public DistributedLockService(RedissonClient redisson) {
        this.redisson = redisson;
    }

    /**
     * Chạy {@code action} khi giữ được khoá, tự nhả khoá sau khi xong.
     *
     * @throws BusinessException {@code LOCK_CONFLICT} nếu không giành được khoá trong thời gian chờ
     */
    public <T> T executeWithLock(String resource, Duration wait, Duration lease, Supplier<T> action) {
        RLock lock = redisson.getLock("lock:" + resource);
        boolean acquired = false;
        try {
            acquired = lock.tryLock(wait.toMillis(), lease.toMillis(), TimeUnit.MILLISECONDS);
            if (!acquired) {
                throw BusinessException.lockConflict(
                        "Tài nguyên '%s' đang được xử lý bởi yêu cầu khác, vui lòng thử lại.".formatted(resource));
            }
            return action.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw BusinessException.lockConflict("Bị ngắt khi chờ khoá cho '%s'.".formatted(resource));
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public <T> T executeWithLock(String resource, Supplier<T> action) {
        return executeWithLock(resource, DEFAULT_WAIT, DEFAULT_LEASE, action);
    }

    public String tableLock(Long tableId) {
        return "table:" + tableId;
    }

    public String orderLock(java.util.UUID orderId) {
        return "order:" + orderId;
    }
}
