package com.booking.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "kitchen_order_items")
@Getter
@Setter
@NoArgsConstructor
public class KitchenOrderItem {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kitchen_order_id", nullable = false)
    private KitchenOrder kitchenOrder;

    @Column(name = "dish_id", nullable = false)
    private String dishId;

    @Column(name = "dish_name", nullable = false)
    private String dishName;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private KitchenOrderStatus status = KitchenOrderStatus.NEW;

    @Column(name = "note")
    private String note;

    public KitchenOrderItem(String dishId, String dishName, int quantity, String note) {
        this.id = UUID.randomUUID();
        this.dishId = dishId;
        this.dishName = dishName;
        this.quantity = quantity;
        this.note = note;
        this.status = KitchenOrderStatus.NEW;
    }
}
