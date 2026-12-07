package com.booking.booking.stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Quản lý các kết nối SSE theo {@code bookingId} để đẩy trạng thái bàn/đơn realtime.
 *
 * <p>Mỗi booking có thể có nhiều subscriber (nhiều tab/thiết bị). Emitter lỗi/timeout
 * sẽ tự được dọn khỏi registry.</p>
 */
@Component
public class BookingStatusStream {

    private static final Logger log = LoggerFactory.getLogger(BookingStatusStream.class);

    /** Timeout SSE: 30 phút, client tự reconnect khi hết. */
    private static final long SSE_TIMEOUT_MILLIS = Duration.ofMinutes(30).toMillis();

    private final Map<UUID, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(UUID bookingId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        emitters.computeIfAbsent(bookingId, key -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> remove(bookingId, emitter));
        emitter.onTimeout(() -> remove(bookingId, emitter));
        emitter.onError(error -> remove(bookingId, emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("bookingId", bookingId.toString())));
        } catch (IOException e) {
            remove(bookingId, emitter);
        }
        return emitter;
    }

    public void publish(UUID bookingId, Object payload) {
        List<SseEmitter> subscribers = emitters.get(bookingId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("status").data(payload));
            } catch (Exception ex) {
                log.debug("SSE emitter lỗi cho booking {}: {}", bookingId, ex.getMessage());
                remove(bookingId, emitter);
            }
        }
    }

    private void remove(UUID bookingId, SseEmitter emitter) {
        List<SseEmitter> subscribers = emitters.get(bookingId);
        if (subscribers != null) {
            subscribers.remove(emitter);
            if (subscribers.isEmpty()) {
                emitters.remove(bookingId);
            }
        }
    }
}
