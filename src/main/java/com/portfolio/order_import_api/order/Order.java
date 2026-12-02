package com.portfolio.order_import_api.order;


import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_order_id", length = 255, nullable = false)
    private String externalOrderId;

    @Column(name = "ordered_at", nullable = false)
    private Instant orderedAt;

    @Column(name = "total_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal totalAmount;

    protected Order(){}

    public Order(String externalOrderId, Instant orderedAt, BigDecimal totalAmount) {
        this.externalOrderId = externalOrderId;
        this.orderedAt = orderedAt;
        this.totalAmount = totalAmount;
    }

    public Long getId() {
        return id;
    }

    public String getExternalOrderId() {
        return externalOrderId;
    }

    public Instant getOrderedAt() {
        return orderedAt;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }
}
