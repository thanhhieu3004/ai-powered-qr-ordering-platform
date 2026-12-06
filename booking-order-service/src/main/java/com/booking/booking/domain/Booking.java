package com.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Lượt đặt bàn. {@code idempotencyKey} đảm bảo tạo trùng request chỉ sinh 1 booking.
 */
@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
public class Booking {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "table_id", nullable = false)
    private Long tableId;

    @Column(name = "customer_phone", nullable = false)
    private String customerPhone;

    @Column(name = "customer_name", nullable = false)
    private String customerName;

    @Column(name = "party_size", nullable = false)
    private Integer partySize;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status;

    @Column(name = "note")
    private String note;

    @Column(name = "idempotency_key", unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    public Booking(UUID id, Long tableId, String customerPhone, String customerName, Integer partySize,
                   Instant startTime, Instant endTime, String note, String idempotencyKey) {
        this.id = id;
        this.tableId = tableId;
        this.customerPhone = customerPhone;
        this.customerName = customerName;
        this.partySize = partySize;
        this.startTime = startTime;
        this.endTime = endTime;
        this.note = note;
        this.idempotencyKey = idempotencyKey;
        this.status = BookingStatus.CONFIRMED;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }
}
