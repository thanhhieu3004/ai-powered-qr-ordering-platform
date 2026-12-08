package com.booking.booking.service;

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

import java.util.List;
import java.util.UUID;

/**
 * Nghiệp vụ bàn: CRUD (xoá mềm), quản lý QR code và chuyển trạng thái theo state machine.
 */
@Service
@RequiredArgsConstructor
public class TableService {

    /** Đơn nhà hàng duy nhất (single-tenant) - bàn mới luôn thuộc nhà hàng này. */
    private static final long DEFAULT_RESTAURANT_ID = 1L;

    private final TableRepository tableRepository;
    private final TableStateMachine tableStateMachine;
    private final OutboxWriter outboxWriter;
    private final TableMapper tableMapper;
    private final TableQrService tableQrService;

    // ---------- Public reads ----------

    /** Danh sách bàn còn hoạt động (dùng cho khách / KDS). */
    public List<TableDtos.TableResponse> findAll() {
        return tableRepository.findAllByDeletedAtIsNullOrderByNumberAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    public TableDtos.TableResponse findByQrCode(UUID qrCode) {
        RestaurantTable table = tableRepository.findByQrCodeAndDeletedAtIsNull(qrCode)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy bàn với mã QR " + qrCode));
        ensureQr(table);
        return toResponse(table);
    }

    public RestaurantTable requireTable(Long tableId) {
        return tableRepository.findByIdAndDeletedAtIsNull(tableId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy bàn " + tableId));
    }

    // ---------- Admin CRUD ----------

    /** Danh sách bàn cho admin; {@code includeDeleted=true} trả cả bàn đã xoá mềm. */
    public List<TableDtos.AdminTableResponse> findAllForAdmin(boolean includeDeleted) {
        List<RestaurantTable> tables = includeDeleted
                ? tableRepository.findAllByOrderByNumberAsc()
                : tableRepository.findAllByDeletedAtIsNullOrderByNumberAsc();
        return tables.stream()
                .map(this::toAdminResponse)
                .toList();
    }

    @Transactional
    public TableDtos.AdminTableResponse create(TableDtos.CreateTableRequest request) {
        validateUniqueNumber(request.number(), null);
        RestaurantTable table = tableMapper.toEntity(DEFAULT_RESTAURANT_ID, request);
        tableQrService.ensureQr(table);
        RestaurantTable saved = tableRepository.save(table);
        return toAdminResponse(saved);
    }

    @Transactional
    public TableDtos.AdminTableResponse update(Long id, TableDtos.UpdateTableRequest request) {
        RestaurantTable table = requireTable(id);
        validateUniqueNumber(request.number(), id);
        tableMapper.updateEntity(request, table);
        RestaurantTable saved = tableRepository.save(table);
        return toAdminResponse(saved);
    }

    /** Xoá mềm: đánh dấu deletedAt, giữ nguyên dữ liệu và lịch sử đơn. */
    @Transactional
    public void softDelete(Long id) {
        RestaurantTable table = requireTable(id);
        table.markDeleted();
        tableRepository.save(table);
    }

    // ---------- QR management ----------

    /** Sinh mã QR hoàn toàn mới (đổi UUID -> link cũ hết hiệu lực) và render lại ảnh. */
    @Transactional
    public TableDtos.AdminTableResponse regenerateQr(Long id) {
        RestaurantTable table = requireTable(id);
        table.setQrCode(UUID.randomUUID());
        table.setQrCodeImageUrl(null);
        table.touch();
        tableQrService.ensureQr(table);
        RestaurantTable saved = tableRepository.save(table);
        return toAdminResponse(saved);
    }

    /** Chỉ render lại ảnh QR từ mã hiện tại (giữ nguyên link đã in). */
    @Transactional
    public TableDtos.AdminTableResponse regenerateQrImage(Long id) {
        RestaurantTable table = requireTable(id);
        table.setQrCodeImageUrl(null);
        table.touch();
        tableQrService.ensureQr(table);
        RestaurantTable saved = tableRepository.save(table);
        return toAdminResponse(saved);
    }

    // ---------- State machine ----------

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

    // ---------- Helpers ----------

    private void validateUniqueNumber(String number, Long excludeId) {
        String normalized = number.trim();
        boolean exists = excludeId == null
                ? tableRepository.existsByNumberAndDeletedAtIsNull(normalized)
                : tableRepository.existsByNumberAndDeletedAtIsNullAndIdNot(normalized, excludeId);
        if (exists) {
            throw BusinessException.conflict("Số bàn '" + normalized + "' đã tồn tại");
        }
    }

    private TableDtos.TableResponse toResponse(RestaurantTable table) {
        ensureQr(table);
        return tableMapper.toResponse(table, tableQrService.orderUrl(table.getQrCode()));
    }

    private TableDtos.AdminTableResponse toAdminResponse(RestaurantTable table) {
        ensureQr(table);
        return tableMapper.toAdminResponse(table, tableQrService.orderUrl(table.getQrCode()));
    }

    /** Backfill qrCode/ảnh QR nếu thiếu (dữ liệu cũ). */
    private void ensureQr(RestaurantTable table) {
        if (tableQrService.ensureQr(table)) {
            tableRepository.save(table);
        }
    }
}