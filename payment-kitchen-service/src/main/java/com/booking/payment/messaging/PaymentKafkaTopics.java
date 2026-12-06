package com.booking.payment.messaging;

public final class PaymentKafkaTopics {

    /** Consume từ booking-order */
    public static final String ORDER_CONFIRMED = "order.confirmed";

    /** Produce */
    public static final String PAYMENT_SUCCESS = "payment.success";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String KITCHEN_ORDER_CREATED = "kitchen.order.created";
    public static final String KITCHEN_FOOD_READY = "kitchen.food.ready";

    private PaymentKafkaTopics() {
    }
}
