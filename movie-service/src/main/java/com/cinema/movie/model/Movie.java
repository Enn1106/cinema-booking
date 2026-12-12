package com.cinema.movie.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "movies")
public class Movie {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public String title;

    @Column(length = 2000)
    public String description;

    public String genre;
    public Integer durationMinutes;
    public Double rating;

    /** Phân loại độ tuổi: P, T13, T16, T18. */
    public String ageRating;

    public String posterUrl;
    public String trailerUrl;

    /** NOW_SHOWING, COMING_SOON hoặc ENDED. */
    @Column(nullable = false)
    public String status = "NOW_SHOWING";

    public Instant createdAt = Instant.now();
}
