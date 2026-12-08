package com.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Bàn nhà hàng. Mỗi bàn có một {@code qrCode} riêng để khách quét và gọi món.
 * {@code version} dùng cho optimistic locking; {@code deletedAt} dùng cho xoá mềm.
 */
@Entity
@Table(name = "tables")
@Getter
@Setter
@NoArgsConstructor
public class RestaurantTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Đơn nhà hàng duy nhất (single-tenant). Giữ cột để tương thích schema cũ. */
    @Column(name = "restaurant_id", nullable = false)
    private Long restaurantId;

    @Column(name = "number", nullable = false)
    private String number;

    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TableStatus status = TableStatus.EMPTY;

    /** Mã QR định danh bàn, dùng cho URL gọi món công khai /t/{qrCode}. */
    @Column(name = "qr_code", nullable = false, unique = true)
    private UUID qrCode;

    /** Ảnh QR dạng data URL (base64 PNG) để in/dán lên bàn. */
    @Column(name = "qr_code_image_url", columnDefinition = "text")
    private String qrCodeImageUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Thời điểm xoá mềm; {@code null} nghĩa là bàn còn hoạt động. */
    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Version
    @Column(name = "version")
    private Long version;

    public RestaurantTable(Long restaurantId, String number, Integer capacity) {
        this.restaurantId = restaurantId;
        this.number = number;
        this.capacity = capacity;
        this.status = TableStatus.EMPTY;
        this.qrCode = UUID.randomUUID();
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    /** Bàn đã bị xoá mềm hay chưa. */
    public boolean isDeleted() {
        return deletedAt != null;
    }

    /** Đánh dấu xoá mềm (không xoá vật lý khỏi DB). */
    public void markDeleted() {
        this.deletedAt = Instant.now();
        this.updatedAt = this.deletedAt;
    }

    /** Cập nhật mốc thời gian sửa đổi. */
    public void touch() {
        this.updatedAt = Instant.now();
    }
}