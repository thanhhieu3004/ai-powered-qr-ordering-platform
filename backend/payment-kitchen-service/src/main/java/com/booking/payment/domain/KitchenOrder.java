package com.booking.payment.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Đơn bếp (KDS) sinh ra từ event {@code order.confirmed}.
 */
@Entity
@Table(name = "kitchen_orders")
@Getter
@Setter
@NoArgsConstructor
public class KitchenOrder {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "table_id")
    private Long tableId;

    @Column(name = "kitchen_id", nullable = false)
    private String kitchenId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private KitchenOrderStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @OneToMany(mappedBy = "kitchenOrder", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<KitchenOrderItem> items = new ArrayList<>();

    public KitchenOrder(UUID orderId, Long tableId, String kitchenId) {
        this.id = UUID.randomUUID();
        this.orderId = orderId;
        this.tableId = tableId;
        this.kitchenId = kitchenId;
        this.status = KitchenOrderStatus.NEW;
        this.createdAt = Instant.now();
    }

    public void addItem(KitchenOrderItem item) {
        item.setKitchenOrder(this);
        items.add(item);
    }
}
