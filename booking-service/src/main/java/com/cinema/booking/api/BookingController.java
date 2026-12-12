package com.cinema.booking.api;

import com.cinema.booking.client.NotificationClient;
import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Auth;
import com.cinema.booking.model.Booking;
import com.cinema.booking.model.BookingHistory;
import com.cinema.booking.model.Payment;
import com.cinema.booking.service.BookingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final BookingService service;
    private final NotificationClient notifier;

    public BookingController(BookingService service, NotificationClient notifier) {
        this.service = service;
        this.notifier = notifier;
    }

    public record CreateRequest(@NotNull Long showtimeId, @NotEmpty List<String> seats) {}

    public record PayRequest(String method, Boolean success) {}

    public record ReasonRequest(String reason) {}

    public record HistoryView(String from, String to, Long changedBy, String changedAt) {}

    /** Công khai: ghế đã bị chiếm (đang giữ hoặc đã bán) của một suất chiếu, để tô màu sơ đồ ghế. */
    @GetMapping("/showtimes/{showtimeId}/seats")
    public Map<String, Object> seats(@PathVariable Long showtimeId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("showtimeId", showtimeId);
        m.put("taken", service.takenSeats(showtimeId));
        m.put("holdMinutes", service.holdMinutes());
        return m;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Booking create(HttpServletRequest req, @Valid @RequestBody CreateRequest r) {
        Auth.User u = Auth.require(req, "USER", "ADMIN");
        Booking b;
        try {
            b = service.create(u, r.showtimeId(), r.seats());
        } catch (DataIntegrityViolationException e) {
            // Hai người cùng bấm đặt một ghế: người đến sau bị ràng buộc UNIQUE từ chối.
            throw new ApiException(409, "SEAT_TAKEN", "Ghế vừa được người khác đặt, vui lòng chọn ghế khác");
        }
        notifier.send(u.id(), "BOOKING_CREATED", "Đã giữ ghế, chờ thanh toán",
                "Phim \"" + b.movieTitle + "\" lúc " + b.startTime.format(FMT) + ", ghế " + b.seats
                        + ". Vui lòng thanh toán trong " + service.holdMinutes() + " phút.");
        return b;
    }

    @GetMapping("/mine")
    public List<Booking> mine(HttpServletRequest req) {
        return service.mine(Auth.require(req).id());
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(HttpServletRequest req, @PathVariable Long id) {
        Auth.User u = Auth.require(req);
        Booking b = service.ownedBy(u, service.find(id));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("booking", b);
        m.put("payments", service.paymentsOf(id));
        return m;
    }

    @GetMapping("/{id}/history")
    public List<HistoryView> history(HttpServletRequest req, @PathVariable Long id) {
        Auth.User u = Auth.require(req);
        service.ownedBy(u, service.find(id));
        return service.historyOf(id).stream()
                .map((BookingHistory h) -> new HistoryView(h.fromStatus, h.toStatus, h.changedBy, h.changedAt.toString())).toList();
    }

    /** Thanh toán giả lập. Body: {"method":"MOMO"} hoặc {"success":false} để mô phỏng thất bại. */
    @PostMapping("/{id}/pay")
    public Booking pay(HttpServletRequest req, @PathVariable Long id, @RequestBody(required = false) PayRequest r) {
        Auth.User u = Auth.require(req);
        String method = r == null ? null : r.method();
        boolean success = r == null || r.success() == null || r.success();
        BookingService.PayResult res = service.pay(u, id, method, success);
        if (res.expired()) throw new ApiException(409, "BOOKING_EXPIRED", "Đơn đã hết hạn giữ ghế, vui lòng đặt lại");
        if (res.failed()) throw new ApiException(402, "PAYMENT_FAILED", "Thanh toán thất bại, vui lòng thử lại");
        Booking b = res.booking();
        if (res.changed()) {
            notifier.send(b.userId, "BOOKING_PAID", "Thanh toán thành công, vé đã sẵn sàng",
                    "Mã vé " + b.ticketCode + " cho phim \"" + b.movieTitle + "\" lúc " + b.startTime.format(FMT) + ", ghế " + b.seats + ".");
        }
        return b;
    }

    @PatchMapping("/{id}/cancel")
    public Booking cancel(HttpServletRequest req, @PathVariable Long id, @RequestBody(required = false) ReasonRequest r) {
        Auth.User u = Auth.require(req);
        BookingService.CancelResult res = service.cancel(u, id, r == null ? null : r.reason());
        Booking b = res.booking();
        notifier.send(b.userId, "BOOKING_CANCELLED", "Đơn đặt vé đã được hủy",
                "Đơn vé \"" + b.movieTitle + "\" (ghế " + b.seats + ") đã hủy" + (res.wasPaid() ? ", tiền sẽ được hoàn lại." : "."));
        return b;
    }

    // ------------------------------------------------------------------ quản trị

    @GetMapping("/admin/all")
    public List<Booking> all(HttpServletRequest req) {
        Auth.require(req, "ADMIN");
        return service.all();
    }

    @GetMapping("/admin/stats")
    public Map<String, Object> stats(HttpServletRequest req) {
        Auth.require(req, "ADMIN");
        return service.stats();
    }

    /** Soát vé tại rạp bằng mã vé. */
    @PatchMapping("/checkin/{ticketCode}")
    public Booking checkin(HttpServletRequest req, @PathVariable String ticketCode) {
        Auth.User u = Auth.require(req, "ADMIN");
        return service.checkin(u, ticketCode);
    }
}
