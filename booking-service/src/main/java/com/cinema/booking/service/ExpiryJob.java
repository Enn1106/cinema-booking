package com.cinema.booking.service;

import com.cinema.booking.client.NotificationClient;
import com.cinema.booking.model.Booking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Cứ 30 giây quét đơn chờ thanh toán quá hạn, nhả ghế và báo cho người đặt. */
@Component
public class ExpiryJob {
    private static final Logger log = LoggerFactory.getLogger(ExpiryJob.class);
    private final BookingService service;
    private final NotificationClient notifier;

    public ExpiryJob(BookingService service, NotificationClient notifier) {
        this.service = service;
        this.notifier = notifier;
    }

    @Scheduled(fixedDelay = 30000, initialDelay = 20000)
    public void run() {
        for (Booking b : service.expireOverdue()) {
            log.info("Đơn {} hết hạn giữ ghế, đã nhả ghế {}", b.id, b.seats);
            notifier.send(b.userId, "BOOKING_EXPIRED", "Đơn đặt vé đã hết hạn",
                    "Đơn vé \"" + b.movieTitle + "\" (ghế " + b.seats + ") đã hết hạn giữ ghế do chưa thanh toán.");
        }
    }
}
