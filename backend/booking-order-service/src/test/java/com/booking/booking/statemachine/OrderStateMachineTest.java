package com.booking.booking.statemachine;

import com.booking.booking.domain.OrderEvent;
import com.booking.booking.domain.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStateMachineTest {

    private final OrderStateMachine machine = new OrderStateMachine();

    @Test
    void happyPathFromDraftToPaid() {
        assertThat(machine.fire(OrderStatus.DRAFT, OrderEvent.CONFIRM)).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(machine.fire(OrderStatus.CONFIRMED, OrderEvent.START_PREPARING)).isEqualTo(OrderStatus.PREPARING);
        assertThat(machine.fire(OrderStatus.PREPARING, OrderEvent.MARK_READY)).isEqualTo(OrderStatus.READY);
        assertThat(machine.fire(OrderStatus.READY, OrderEvent.SERVE)).isEqualTo(OrderStatus.SERVED);
        assertThat(machine.fire(OrderStatus.SERVED, OrderEvent.PAY)).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void cancelFromConfirmed() {
        assertThat(machine.fire(OrderStatus.CONFIRMED, OrderEvent.CANCEL)).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void rejectsPayBeforeServed() {
        assertThatThrownBy(() -> machine.fire(OrderStatus.DRAFT, OrderEvent.PAY))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}
