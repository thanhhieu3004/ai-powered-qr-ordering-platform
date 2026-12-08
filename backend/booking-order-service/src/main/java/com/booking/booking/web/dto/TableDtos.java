package com.booking.booking.web.dto;

import com.booking.booking.domain.TableStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO cho API bàn.
 */
public final class TableDtos {

    private TableDtos() {
    }

    /** Tạo bàn mới (không cần floor/multi-restaurant). */
    public record CreateTableRequest(
            @NotBlank(message = "Số bàn không được để trống")
            @Size(max = 20, message = "Số bàn tối đa 20 ký tự") String number,
            @NotNull(message = "Sức chứa không được để trống")
            @Min(value = 1, message = "Sức chứa tối thiểu 1")
            @Max(value = 99, message = "Sức chứa tối đa 99") Integer capacity) {
    }

    /** Cập nhật thông tin bàn. */
    public record UpdateTableRequest(
            @NotBlank(message = "Số bàn không được để trống")
            @Size(max = 20, message = "Số bàn tối đa 20 ký tự") String number,
            @NotNull(message = "Sức chứa không được để trống")
            @Min(value = 1, message = "Sức chứa tối thiểu 1")
            @Max(value = 99, message = "Sức chứa tối đa 99") Integer capacity) {
    }

    /** Response công khai (khách quét QR / xem danh sách bàn). */
    public record TableResponse(
            Long id,
            String number,
            int capacity,
            TableStatus status,
            UUID qrCode,
            String qrCodeUrl,
            String qrCodeImageUrl) {
    }

    /** Response cho admin, có thêm thời gian tạo/sửa/xoá. */
    public record AdminTableResponse(
            Long id,
            String number,
            int capacity,
            TableStatus status,
            UUID qrCode,
            String qrCodeUrl,
            String qrCodeImageUrl,
            Instant createdAt,
            Instant updatedAt,
            Instant deletedAt) {
    }
}