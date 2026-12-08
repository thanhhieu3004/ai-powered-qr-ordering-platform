package com.booking.booking.statemachine;

import com.booking.booking.domain.TableEvent;
import com.booking.booking.domain.TableStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TableStateMachineTest {

    private final TableStateMachine machine = new TableStateMachine();

    @Test
    void happyPathFromEmptyToPaidAndBack() {
        assertThat(machine.fire(TableStatus.EMPTY, TableEvent.START_ORDER)).isEqualTo(TableStatus.ORDERING);
        assertThat(machine.fire(TableStatus.ORDERING, TableEvent.PAY)).isEqualTo(TableStatus.PAID);
        assertThat(machine.fire(TableStatus.PAID, TableEvent.COMPLETE)).isEqualTo(TableStatus.EMPTY);
    }

    @Test
    void cancelFromOrdering() {
        assertThat(machine.fire(TableStatus.ORDERING, TableEvent.CANCEL)).isEqualTo(TableStatus.CANCELLED);
        assertThat(machine.fire(TableStatus.CANCELLED, TableEvent.COMPLETE)).isEqualTo(TableStatus.EMPTY);
    }

    @Test
    void rejectsInvalidTransition() {
        assertThatThrownBy(() -> machine.fire(TableStatus.EMPTY, TableEvent.PAY))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(machine.canFire(TableStatus.EMPTY, TableEvent.START_ORDER)).isTrue();
        assertThat(machine.canFire(TableStatus.EMPTY, TableEvent.PAY)).isFalse();
    }
}
