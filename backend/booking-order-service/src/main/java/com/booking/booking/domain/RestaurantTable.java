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

/**
 * Bàn nhà hàng. {@code version} dùng cho optimistic locking.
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

    @Column(name = "restaurant_id", nullable = false)
    private Long restaurantId;

    @Column(name = "floor_id")
    private Long floorId;

    @Column(name = "number", nullable = false)
    private String number;

    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TableStatus status = TableStatus.EMPTY;

    @Version
    @Column(name = "version")
    private Long version;

    public RestaurantTable(Long restaurantId, Long floorId, String number, Integer capacity) {
        this.restaurantId = restaurantId;
        this.floorId = floorId;
        this.number = number;
        this.capacity = capacity;
        this.status = TableStatus.EMPTY;
    }
}
