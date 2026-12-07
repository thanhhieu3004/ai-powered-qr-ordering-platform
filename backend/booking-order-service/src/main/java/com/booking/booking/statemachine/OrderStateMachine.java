package com.booking.booking.statemachine;

import com.booking.booking.domain.OrderEvent;
import com.booking.booking.domain.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * State machine cho trạng thái đơn:
 * <pre>
 * DRAFT --CONFIRM--> CONFIRMED --START_PREPARING--> PREPARING --MARK_READY--> READY --SERVE--> SERVED --PAY--> PAID
 * DRAFT/CONFIRMED/PREPARING/READY/SERVED --CANCEL--> CANCELLED
 * </pre>
 */
@Component
public class OrderStateMachine extends StateMachine<OrderStatus, OrderEvent> {

    public OrderStateMachine() {
        super("đơn", buildTransitions());
    }

    private static Map<OrderStatus, Map<OrderEvent, OrderStatus>> buildTransitions() {
        Map<OrderStatus, Map<OrderEvent, OrderStatus>> transitions = newTransitions();
        allow(transitions, OrderStatus.DRAFT, OrderEvent.CONFIRM, OrderStatus.CONFIRMED);
        allow(transitions, OrderStatus.DRAFT, OrderEvent.CANCEL, OrderStatus.CANCELLED);
        allow(transitions, OrderStatus.CONFIRMED, OrderEvent.START_PREPARING, OrderStatus.PREPARING);
        allow(transitions, OrderStatus.CONFIRMED, OrderEvent.CANCEL, OrderStatus.CANCELLED);
        allow(transitions, OrderStatus.PREPARING, OrderEvent.MARK_READY, OrderStatus.READY);
        allow(transitions, OrderStatus.PREPARING, OrderEvent.CANCEL, OrderStatus.CANCELLED);
        allow(transitions, OrderStatus.READY, OrderEvent.SERVE, OrderStatus.SERVED);
        allow(transitions, OrderStatus.READY, OrderEvent.CANCEL, OrderStatus.CANCELLED);
        allow(transitions, OrderStatus.SERVED, OrderEvent.PAY, OrderStatus.PAID);
        allow(transitions, OrderStatus.SERVED, OrderEvent.CANCEL, OrderStatus.CANCELLED);
        return transitions;
    }
}
