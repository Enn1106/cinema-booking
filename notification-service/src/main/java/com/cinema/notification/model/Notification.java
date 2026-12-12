package com.cinema.notification.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notif_user", columnList = "userId"))
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long userId;

    public String type;
    public String title;

    @Column(length = 1000)
    public String content;

    @Column(name = "is_read")
    public boolean read;

    public Instant createdAt = Instant.now();
}
