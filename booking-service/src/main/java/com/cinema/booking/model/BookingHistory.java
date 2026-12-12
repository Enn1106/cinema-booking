package com.cinema.booking.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "booking_status_history")
public class BookingHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long bookingId;
    public String fromStatus;
    public String toStatus;
    public Long changedBy;
    public Instant changedAt = Instant.now();
}
