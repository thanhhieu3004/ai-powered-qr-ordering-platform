package com.booking.menu.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Một dòng trong combo (embeddable, lưu trong bảng combo_details).
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class ComboDetail {

    @Column(name = "dish_id", nullable = false)
    private String dishId;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    public ComboDetail(String dishId, int quantity) {
        this.dishId = dishId;
        this.quantity = quantity;
    }
}
