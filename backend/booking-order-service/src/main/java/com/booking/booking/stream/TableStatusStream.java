package com.booking.booking.stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Quản lý các kết nối SSE theo {@code tableId} để đẩy trạng thái bàn/đơn realtime
 * cho khách đang gọi món tại bàn.
 *
 * <p>Mỗi bàn có thể có nhiều subscriber (nhiều thiết bị). Emitter lỗi/timeout
 * sẽ tự được dọn khỏi registry.</p>
 */
@Component
public class TableStatusStream {

    private static final Logger log = LoggerFactory.getLogger(TableStatusStream.class);

    /** Timeout SSE: 30 phút, client tự reconnect khi hết. */
    private static final long SSE_TIMEOUT_MILLIS = Duration.ofMinutes(30).toMillis();

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(Long tableId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        emitters.computeIfAbsent(tableId, key -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> remove(tableId, emitter));
        emitter.onTimeout(() -> remove(tableId, emitter));
        emitter.onError(error -> remove(tableId, emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("tableId", tableId)));
        } catch (IOException e) {
            remove(tableId, emitter);
        }
        return emitter;
    }

    public void publish(Long tableId, Object payload) {
        List<SseEmitter> subscribers = emitters.get(tableId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("status").data(payload));
            } catch (Exception ex) {
                log.debug("SSE emitter lỗi cho bàn {}: {}", tableId, ex.getMessage());
                remove(tableId, emitter);
            }
        }
    }

    private void remove(Long tableId, SseEmitter emitter) {
        List<SseEmitter> subscribers = emitters.get(tableId);
        if (subscribers != null) {
            subscribers.remove(emitter);
            if (subscribers.isEmpty()) {
                emitters.remove(tableId);
            }
        }
    }
}
