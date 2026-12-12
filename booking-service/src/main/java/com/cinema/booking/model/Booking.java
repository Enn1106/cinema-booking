package com.cinema.booking.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Đơn đặt vé. Thông tin phim, rạp, giờ chiếu được chụp lại lúc đặt để hiển thị mà không phải gọi Movie Service mỗi lần xem danh sách.
 * Trạng thái: PENDING_PAYMENT, PAID, USED, CANCELLED, EXPIRED.
 */
@Entity
@Table(name = "bookings", indexes = {
        @Index(name = "idx_booking_user", columnList = "userId"),
        @Index(name = "idx_booking_showtime", columnList = "showtimeId"),
        @Index(name = "idx_booking_status", columnList = "status")
})
public class Booking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long showtimeId;

    public Long movieId;
    public String movieTitle;
    public String cinemaName;
    public String room;
    public LocalDateTime startTime;

    @Column(nullable = false)
    public Long userId;

    public String userName;

    /** Danh sách ghế, ví dụ "C4,C5". */
    @Column(length = 200)
    public String seats;

    public int seatCount;

    @Column(precision = 12, scale = 0)
    public BigDecimal totalAmount;

    @Column(nullable = false)
    public String status = "PENDING_PAYMENT";

    /** Mã vé (quét tại rạp), chỉ có sau khi thanh toán. */
    public String ticketCode;

    /** Hết hạn giữ ghế nếu chưa thanh toán. */
    public Instant expiresAt;

    public Instant createdAt = Instant.now();
    public Instant paidAt;
    public String cancelReason;
}
