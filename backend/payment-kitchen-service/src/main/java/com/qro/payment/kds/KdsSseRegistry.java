package com.qro.payment.kds;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Registry các kết nối SSE của màn hình bếp (KDS).
 */
@Component
public class KdsSseRegistry {

    private static final Logger log = LoggerFactory.getLogger(KdsSseRegistry.class);
    private static final long TIMEOUT_MILLIS = 30L * 60 * 1000;

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public SseEmitter register() {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        emitters.add(emitter);
        emitter.onCompletion(() -> remove(emitter));
        emitter.onTimeout(() -> remove(emitter));
        emitter.onError(error -> remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data("connected"));
        } catch (Exception e) {
            remove(emitter);
        }
        return emitter;
    }

    public void broadcast(Object payload) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("kds").data(payload));
            } catch (Exception e) {
                log.debug("SSE KDS lỗi: {}", e.getMessage());
                remove(emitter);
            }
        }
    }

    private void remove(SseEmitter emitter) {
        emitters.remove(emitter);
    }
}
