package com.booking.booking.service;

import com.booking.booking.domain.Booking;
import com.booking.booking.domain.BookingStatus;
import com.booking.booking.domain.RestaurantTable;
import com.booking.booking.domain.TableEvent;
import com.booking.booking.domain.TableStatus;
import com.booking.booking.event.Events;
import com.booking.booking.event.KafkaTopics;
import com.booking.booking.lock.DistributedLockService;
import com.booking.booking.outbox.OutboxWriter;
import com.booking.booking.repository.BookingRepository;
import com.booking.booking.stream.BookingStatusStream;
import com.booking.booking.stream.StatusUpdate;
import com.booking.booking.web.dto.BookingDtos;
import com.booking.booking.web.mapper.BookingMapper;
import com.booking.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Nghiệp vụ đặt bàn: idempotency + Redisson lock + kiểm tra trùng giờ + state machine.
 */
@Service
@RequiredArgsConstructor
public class BookingService {

    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN);

    private final BookingRepository bookingRepository;
    private final TableService tableService;
    private final DistributedLockService lockService;
    private final OutboxWriter outboxWriter;
    private final BookingMapper bookingMapper;
    private final BookingStatusStream statusStream;
    private final TransactionTemplate transactionTemplate;

    public BookingDtos.BookingResponse create(BookingDtos.CreateBookingRequest request, String idempotencyKey) {
        validateTimeWindow(request.startTime(), request.endTime());
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw BusinessException.badRequest("Thiếu header 'Idempotency-Key' bắt buộc cho thao tác đặt bàn");
        }

        Booking booking = lockService.executeWithLock(lockService.tableLock(request.tableId()), () ->
                transactionTemplate.execute(status -> persistBooking(request, idempotencyKey)));

        broadcast(booking, "Đặt bàn thành công, bàn đã được giữ chỗ");
        return bookingMapper.toResponse(booking);
    }

    private Booking persistBooking(BookingDtos.CreateBookingRequest request, String idempotencyKey) {
        // Idempotency: cùng key -> trả lại booking cũ (kiểm tra trong lock để tránh race)
        var existing = bookingRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Booking previous = existing.get();
            if (!previous.getTableId().equals(request.tableId())) {
                throw BusinessException.idempotencyConflict(
                        "Idempotency-Key đã dùng cho một đặt bàn khác (bàn " + previous.getTableId() + ")");
            }
            return previous;
        }

        RestaurantTable table = tableService.requireTable(request.tableId());
        if (table.getCapacity() < request.partySize()) {
            throw BusinessException.conflict(
                    "Bàn %s chỉ chứa %d khách, không đủ cho %d khách".formatted(
                            table.getNumber(), table.getCapacity(), request.partySize()));
        }
        boolean overlapping = bookingRepository.existsOverlapping(
                request.tableId(), request.startTime(), request.endTime(), ACTIVE_STATUSES);
        if (overlapping) {
            throw BusinessException.conflict("Bàn đã có đặt chỗ trùng khoảng thời gian yêu cầu");
        }

        Booking booking = new Booking(UUID.randomUUID(), request.tableId(), request.customerPhone(),
                request.customerName(), request.partySize(), request.startTime(), request.endTime(),
                request.note(), idempotencyKey);
        try {
            bookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException ex) {
            // Đua idempotency chỉ xảy ra khi 2 request cùng key song song
            return bookingRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> BusinessException.idempotencyConflict("Không thể tạo đặt bàn (idempotency)"));
        }

        if (table.getStatus() == TableStatus.EMPTY) {
            tableService.transition(request.tableId(), TableEvent.RESERVE);
        }

        outboxWriter.write("BOOKING", booking.getId().toString(), KafkaTopics.BOOKING_CREATED,
                new Events.BookingCreated(booking.getId(), booking.getTableId(), booking.getCustomerName(),
                        booking.getCustomerPhone(), booking.getPartySize(), booking.getStartTime(), booking.getEndTime()));
        return booking;
    }

    public BookingDtos.BookingResponse checkIn(UUID bookingId) {
        Booking booking = lockService.executeWithLock("booking:" + bookingId, () ->
                transactionTemplate.execute(status -> {
                    Booking current = requireBooking(bookingId);
                    if (current.getStatus() != BookingStatus.CONFIRMED) {
                        throw BusinessException.conflict("Chỉ check-in được đặt bàn ở trạng thái CONFIRMED");
                    }
                    current.setStatus(BookingStatus.CHECKED_IN);
                    current.setUpdatedAt(Instant.now());
                    bookingRepository.save(current);
                    tableService.transition(current.getTableId(), TableEvent.CHECK_IN);
                    outboxWriter.write("BOOKING", bookingId.toString(), KafkaTopics.BOOKING_CHECKED_IN,
                            new Events.BookingStatusChanged(bookingId, current.getTableId(), BookingStatus.CHECKED_IN.name()));
                    return current;
                }));

        broadcast(booking, "Khách đã check-in, bàn chuyển sang OCCUPIED");
        return bookingMapper.toResponse(booking);
    }

    public BookingDtos.BookingResponse cancel(UUID bookingId) {
        Booking booking = lockService.executeWithLock("booking:" + bookingId, () ->
                transactionTemplate.execute(status -> {
                    Booking current = requireBooking(bookingId);
                    if (current.getStatus() != BookingStatus.CONFIRMED
                            && current.getStatus() != BookingStatus.CHECKED_IN) {
                        throw BusinessException.conflict("Không thể hủy đặt bàn ở trạng thái " + current.getStatus());
                    }
                    current.setStatus(BookingStatus.CANCELLED);
                    current.setUpdatedAt(Instant.now());
                    bookingRepository.save(current);

                    RestaurantTable table = tableService.requireTable(current.getTableId());
                    if (tableService.canTransition(table.getStatus(), TableEvent.CANCEL)) {
                        tableService.transition(current.getTableId(), TableEvent.CANCEL);
                    }
                    outboxWriter.write("BOOKING", bookingId.toString(), KafkaTopics.BOOKING_CANCELLED,
                            new Events.BookingStatusChanged(bookingId, current.getTableId(), BookingStatus.CANCELLED.name()));
                    return current;
                }));

        broadcast(booking, "Đặt bàn đã hủy");
        return bookingMapper.toResponse(booking);
    }

    public BookingDtos.BookingResponse get(UUID bookingId) {
        return bookingMapper.toResponse(requireBooking(bookingId));
    }

    public SseEmitter streamStatus(UUID bookingId) {
        requireBooking(bookingId);
        return statusStream.register(bookingId);
    }

    private Booking requireBooking(UUID bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy đặt bàn " + bookingId));
    }

    private void validateTimeWindow(Instant startTime, Instant endTime) {
        if (!endTime.isAfter(startTime)) {
            throw BusinessException.badRequest("endTime phải sau startTime");
        }
    }

    private void broadcast(Booking booking, String message) {
        statusStream.publish(booking.getId(),
                StatusUpdate.booking(booking.getId(), booking.getTableId(), booking.getStatus(), message));
    }
}
