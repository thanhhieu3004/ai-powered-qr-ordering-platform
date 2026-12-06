package com.booking.booking.statemachine;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Máy trạng thái tối giản dạng bảng chuyển dịch (transition table).
 *
 * <p>Được khởi tạo với một bảng {@code from -> (event -> to)}. {@link #fire} trả về
 * trạng thái kế tiếp hoặc ném {@link InvalidStateTransitionException} nếu event
 * không hợp lệ với trạng thái hiện tại.</p>
 *
 * @param <S> kiểu enum trạng thái
 * @param <E> kiểu enum sự kiện
 */
public class StateMachine<S extends Enum<S>, E extends Enum<E>> {

    private final String name;
    private final Map<S, Map<E, S>> transitions;

    protected StateMachine(String name, Map<S, Map<E, S>> transitions) {
        this.name = name;
        this.transitions = transitions;
    }

    /**
     * Thực hiện chuyển trạng thái, ném lỗi nếu không hợp lệ.
     */
    public S fire(S current, E event) {
        Map<E, S> byEvent = transitions.get(current);
        S next = byEvent == null ? null : byEvent.get(event);
        if (next == null) {
            throw new InvalidStateTransitionException(name, current, event);
        }
        return next;
    }

    public boolean canFire(S current, E event) {
        Map<E, S> byEvent = transitions.get(current);
        return byEvent != null && byEvent.containsKey(event);
    }

    public String getName() {
        return name;
    }

    protected static <S extends Enum<S>, E extends Enum<E>> Map<S, Map<E, S>> newTransitions() {
        return new LinkedHashMap<>();
    }

    protected static <S extends Enum<S>, E extends Enum<E>> void allow(
            Map<S, Map<E, S>> transitions, S from, E event, S to) {
        transitions.computeIfAbsent(from, key -> new LinkedHashMap<>()).put(event, to);
    }
}
