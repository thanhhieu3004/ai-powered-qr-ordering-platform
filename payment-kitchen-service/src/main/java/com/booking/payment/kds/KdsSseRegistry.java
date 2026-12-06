package com.booking.payment.kds;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Registry các kết nối SSE của màn hình bếp (KDS), gom theo {@code kitchenId}.
 */
@Component
public class KdsSseRegistry {

    private static final Logger log = LoggerFactory.getLogger(KdsSseRegistry.class);
    private static final long TIMEOUT_MILLIS = 30L * 60 * 1000;

    private final Map<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(String kitchenId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        emitters.computeIfAbsent(kitchenId, key -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> remove(kitchenId, emitter));
        emitter.onTimeout(() -> remove(kitchenId, emitter));
        emitter.onError(error -> remove(kitchenId, emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("kitchenId", kitchenId)));
        } catch (Exception e) {
            remove(kitchenId, emitter);
        }
        return emitter;
    }

    public void broadcast(String kitchenId, Object payload) {
        List<SseEmitter> subscribers = emitters.get(kitchenId);
        if (subscribers == null) {
            return;
        }
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("kds").data(payload));
            } catch (Exception e) {
                log.debug("SSE KDS lỗi cho kitchen {}: {}", kitchenId, e.getMessage());
                remove(kitchenId, emitter);
            }
        }
    }

    private void remove(String kitchenId, SseEmitter emitter) {
        List<SseEmitter> subscribers = emitters.get(kitchenId);
        if (subscribers != null) {
            subscribers.remove(emitter);
            if (subscribers.isEmpty()) {
                emitters.remove(kitchenId);
            }
        }
    }
}
