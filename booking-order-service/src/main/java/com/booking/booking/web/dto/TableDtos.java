package com.booking.booking.web.dto;

import com.booking.booking.domain.TableStatus;

/**
 * DTO cho API bàn.
 */
public final class TableDtos {

    private TableDtos() {
    }

    public record AvailableTable(
            Long id,
            String number,
            int capacity,
            TableStatus status) {
    }

    public record TableResponse(
            Long id,
            Long restaurantId,
            Long floorId,
            String number,
            int capacity,
            TableStatus status) {
    }
}
