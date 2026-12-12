package com.cinema.movie.model;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {
    List<Showtime> findByStatusAndStartTimeAfterOrderByStartTime(String status, LocalDateTime after);

    List<Showtime> findByCinemaIdAndRoomAndStatus(Long cinemaId, String room, String status);

    List<Showtime> findAllByOrderByStartTimeDesc();

    boolean existsByMovieId(Long movieId);

    boolean existsByCinemaId(Long cinemaId);

    long countByStartTimeAfter(LocalDateTime after);
}
