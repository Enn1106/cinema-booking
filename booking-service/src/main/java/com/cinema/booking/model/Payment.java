package com.cinema.booking.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Giao dịch thanh toán giả lập (không gọi cổng thật). Trạng thái: SUCCESS, FAILED, REFUNDED. */
@Entity
@Table(name = "payments", indexes = @Index(name = "idx_payment_booking", columnList = "bookingId"))
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long bookingId;

    @Column(precision = 12, scale = 0)
    public BigDecimal amount;

    public String method;
    public String status;
    public String transactionId;
    public Instant createdAt = Instant.now();
}
