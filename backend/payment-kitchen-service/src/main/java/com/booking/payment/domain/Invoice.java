package com.booking.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "invoices")
@Getter
@Setter
@NoArgsConstructor
public class Invoice {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "customer_phone")
    private String customerPhone;

    @Column(name = "items_json", columnDefinition = "text")
    private String itemsJson;

    @Column(name = "total", nullable = false)
    private long total;

    @Column(name = "tax", nullable = false)
    private long tax;

    @Column(name = "discount", nullable = false)
    private long discount;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    public Invoice(UUID transactionId, String customerPhone, String itemsJson, long total, long tax, long discount) {
        this.id = UUID.randomUUID();
        this.transactionId = transactionId;
        this.customerPhone = customerPhone;
        this.itemsJson = itemsJson;
        this.total = total;
        this.tax = tax;
        this.discount = discount;
        this.status = "ISSUED";
    }
}
