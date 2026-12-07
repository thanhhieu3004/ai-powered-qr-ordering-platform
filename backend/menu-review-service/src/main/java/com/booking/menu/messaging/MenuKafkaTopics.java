package com.booking.menu.messaging;

/**
 * Tên Kafka topic cho menu-review-service.
 */
public final class MenuKafkaTopics {

    /** Consume từ booking-order */
    public static final String BOOKING_CREATED = "booking.created";
    public static final String ORDER_CONFIRMED = "order.confirmed";

    /** Produce */
    public static final String DISH_STOCK_CHANGED = "dish.stock.changed";
    public static final String PROMO_STOCK_DEPLETED = "promo.stock.depleted";

    private MenuKafkaTopics() {
    }
}
