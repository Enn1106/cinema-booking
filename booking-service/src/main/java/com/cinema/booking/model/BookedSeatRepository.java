package com.cinema.booking.model;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookedSeatRepository extends JpaRepository<BookedSeat, Long> {
    List<BookedSeat> findByShowtimeId(Long showtimeId);

    List<BookedSeat> findByShowtimeIdAndSeatCodeIn(Long showtimeId, Collection<String> seatCodes);

    void deleteByBookingId(Long bookingId);
}
