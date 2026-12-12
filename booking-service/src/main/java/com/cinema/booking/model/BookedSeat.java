package com.cinema.booking.model;

import jakarta.persistence.*;

/**
 * Ghế đang bị chiếm (đơn chờ thanh toán hoặc đã thanh toán). Ràng buộc UNIQUE (showtime_id, seat_code)
 * do SQL Server bảo đảm, nên hai người cùng đặt một ghế thì chỉ một người thành công, kể cả khi có nhiều bản dịch vụ chạy song song.
 */
@Entity
@Table(name = "booked_seats", uniqueConstraints = @UniqueConstraint(name = "uq_showtime_seat", columnNames = {"showtime_id", "seat_code"}))
public class BookedSeat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "showtime_id", nullable = false)
    public Long showtimeId;

    @Column(name = "seat_code", nullable = false, length = 10)
    public String seatCode;

    public Long bookingId;
}
