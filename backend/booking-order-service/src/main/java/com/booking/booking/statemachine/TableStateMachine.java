package com.booking.booking.statemachine;

import com.booking.booking.domain.TableEvent;
import com.booking.booking.domain.TableStatus;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * State machine cho trạng thái bàn (mô hình QR, không đặt trước):
 * <pre>
 * EMPTY --START_ORDER--> ORDERING --PAY--> PAID --COMPLETE--> EMPTY
 * ORDERING --CANCEL--> CANCELLED --COMPLETE--> EMPTY
 * </pre>
 */
@Component
public class TableStateMachine extends StateMachine<TableStatus, TableEvent> {

    public TableStateMachine() {
        super("bàn", buildTransitions());
    }

    private static Map<TableStatus, Map<TableEvent, TableStatus>> buildTransitions() {
        Map<TableStatus, Map<TableEvent, TableStatus>> transitions = newTransitions();
        allow(transitions, TableStatus.EMPTY, TableEvent.START_ORDER, TableStatus.ORDERING);
        allow(transitions, TableStatus.ORDERING, TableEvent.PAY, TableStatus.PAID);
        allow(transitions, TableStatus.ORDERING, TableEvent.CANCEL, TableStatus.CANCELLED);
        allow(transitions, TableStatus.PAID, TableEvent.COMPLETE, TableStatus.EMPTY);
        allow(transitions, TableStatus.CANCELLED, TableEvent.COMPLETE, TableStatus.EMPTY);
        return transitions;
    }
}
