package com.cinema.notification.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "delivery_logs")
public class DeliveryLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long notificationId;

    /** IN_APP hoặc EMAIL (email chỉ giả lập, ghi log). */
    public String channel;

    public String result;
    public Instant sentAt = Instant.now();
}
