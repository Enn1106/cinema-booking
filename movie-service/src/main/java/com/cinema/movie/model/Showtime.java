package com.cinema.movie.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

/** Suất chiếu: một phim, tại một phòng của một rạp, vào một giờ, kèm sơ đồ ghế (số hàng x số cột) và giá vé. */
@Entity
@Table(name = "showtimes", indexes = {
        @Index(name = "idx_showtime_movie", columnList = "movieId"),
        @Index(name = "idx_showtime_start", columnList = "startTime")
})
public class Showtime {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long movieId;

    @Column(nullable = false)
    public Long cinemaId;

    @Column(nullable = false)
    public String room;

    @Column(nullable = false)
    public LocalDateTime startTime;

    @Column(nullable = false, precision = 12, scale = 0)
    public BigDecimal price;

    /** Định dạng chiếu, ví dụ "2D Phụ đề Việt", "2D Phụ đề Anh", "2D Lồng tiếng". */
    public String format = "2D Phụ đề Việt";

    public int seatRows = 6;
    public int seatCols = 10;

    /** ACTIVE hoặc CANCELLED. */
    @Column(nullable = false)
    public String status = "ACTIVE";

    public Instant createdAt = Instant.now();
}
