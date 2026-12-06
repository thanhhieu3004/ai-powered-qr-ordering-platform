package com.booking.booking.service;

import com.booking.booking.domain.BookingStatus;
import com.booking.booking.domain.RestaurantTable;
import com.booking.booking.domain.TableEvent;
import com.booking.booking.domain.TableStatus;
import com.booking.booking.event.Events;
import com.booking.booking.event.KafkaTopics;
import com.booking.booking.outbox.OutboxWriter;
import com.booking.booking.repository.TableRepository;
import com.booking.booking.statemachine.TableStateMachine;
import com.booking.booking.web.dto.TableDtos;
import com.booking.booking.web.mapper.TableMapper;
import com.booking.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Nghiệp vụ bàn: tìm bàn trống và chuyển trạng thái theo state machine.
 */
@Service
@RequiredArgsConstructor
public class TableService {

    private static final List<TableStatus> BOOKABLE_STATUSES = List.of(TableStatus.EMPTY, TableStatus.RESERVED);
    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN);

    private final TableRepository tableRepository;
    private final TableStateMachine tableStateMachine;
    private final OutboxWriter outboxWriter;
    private final TableMapper tableMapper;

    public List<TableDtos.AvailableTable> findAvailable(Instant startTime, Instant endTime, int partySize) {
        if (!endTime.isAfter(startTime)) {
            throw BusinessException.badRequest("endTime phải sau startTime");
        }
        return tableRepository.findAvailable(partySize, startTime, endTime, BOOKABLE_STATUSES, ACTIVE_BOOKING_STATUSES)
                .stream()
                .map(tableMapper::toAvailable)
                .toList();
    }

    public List<TableDtos.TableResponse> findAll() {
        return tableRepository.findAll().stream().map(tableMapper::toResponse).toList();
    }

    public RestaurantTable requireTable(Long tableId) {
        return tableRepository.findById(tableId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy bàn " + tableId));
    }

    /**
     * Chuyển trạng thái bàn theo state machine, lưu và phát event outbox.
     * Chạy trong transaction hiện hành (hoặc tạo mới nếu gọi độc lập).
     */
    @Transactional
    public RestaurantTable transition(Long tableId, TableEvent event) {
        RestaurantTable table = requireTable(tableId);
        TableStatus next = tableStateMachine.fire(table.getStatus(), event);
        table.setStatus(next);
        RestaurantTable saved = tableRepository.save(table);
        outboxWriter.write("TABLE", String.valueOf(tableId), KafkaTopics.TABLE_STATUS_CHANGED,
                new Events.TableStatusChanged(tableId, next.name()));
        return saved;
    }

    public boolean canTransition(TableStatus status, TableEvent event) {
        return tableStateMachine.canFire(status, event);
    }
}
