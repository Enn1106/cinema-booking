package com.cinema.booking.service;

import com.cinema.booking.client.MovieClient;
import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Auth;
import com.cinema.booking.model.BookedSeat;
import com.cinema.booking.model.BookedSeatRepository;
import com.cinema.booking.model.Booking;
import com.cinema.booking.model.BookingHistory;
import com.cinema.booking.model.BookingHistoryRepository;
import com.cinema.booking.model.BookingRepository;
import com.cinema.booking.model.Payment;
import com.cinema.booking.model.PaymentRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nghiệp vụ đặt vé: giữ ghế, thanh toán giả lập, hủy, hết hạn, soát vé. Mọi chuyển trạng thái qua một máy trạng thái duy nhất. */
@Service
public class BookingService {
    public static final int MAX_SEATS = 8;
    private static final Pattern SEAT = Pattern.compile("^[A-Z][0-9]{1,2}$");
    private static final Set<String> METHODS = Set.of("CARD", "MOMO", "VNPAY", "BANKING");
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BookingRepository bookings;
    private final BookedSeatRepository seatsRepo;
    private final BookingHistoryRepository history;
    private final PaymentRepository payments;
    private final MovieClient movies;

    @Value("${app.hold-minutes:10}")
    private int holdMinutes;

    public BookingService(BookingRepository bookings, BookedSeatRepository seatsRepo, BookingHistoryRepository history,
                          PaymentRepository payments, MovieClient movies) {
        this.bookings = bookings;
        this.seatsRepo = seatsRepo;
        this.history = history;
        this.payments = payments;
        this.movies = movies;
    }

    public record PayResult(Booking booking, boolean changed, boolean expired, boolean failed) {}

    public record CancelResult(Booking booking, boolean wasPaid) {}

    public int holdMinutes() {
        return holdMinutes;
    }

    // ------------------------------------------------------------------ đặt vé

    /** Giữ ghế và tạo đơn. Hai người cùng đặt một ghế: ràng buộc UNIQUE làm một người thất bại (DataIntegrityViolationException). */
    @Transactional
    public Booking create(Auth.User u, Long showtimeId, List<String> seatInput) {
        List<String> seats = normalize(seatInput);
        Map<String, Object> info = movies.showtime(showtimeId);
        if (!Boolean.TRUE.equals(info.get("available"))) {
            throw new ApiException(409, "SHOWTIME_NOT_AVAILABLE", "Suất chiếu đã bắt đầu hoặc đã bị hủy, không thể đặt vé");
        }
        int rows = ((Number) info.get("seatRows")).intValue();
        int cols = ((Number) info.get("seatCols")).intValue();
        for (String s : seats) {
            int row = s.charAt(0) - 'A';
            int col = Integer.parseInt(s.substring(1));
            if (row >= rows || col < 1 || col > cols) {
                throw new ApiException(400, "VALIDATION_ERROR", "Ghế " + s + " không tồn tại trong phòng chiếu");
            }
        }
        List<String> taken = seatsRepo.findByShowtimeIdAndSeatCodeIn(showtimeId, seats).stream().map(b -> b.seatCode).toList();
        if (!taken.isEmpty()) {
            throw new ApiException(409, "SEAT_TAKEN", "Ghế đã có người đặt: " + String.join(", ", taken));
        }
        BigDecimal price = new BigDecimal(String.valueOf(info.get("price"))).setScale(0, RoundingMode.HALF_UP);

        Booking b = new Booking();
        b.showtimeId = showtimeId;
        b.movieId = info.get("movieId") == null ? null : ((Number) info.get("movieId")).longValue();
        b.movieTitle = String.valueOf(info.get("movieTitle"));
        b.cinemaName = String.valueOf(info.get("cinemaName"));
        b.room = String.valueOf(info.get("room"));
        b.startTime = LocalDateTime.parse(String.valueOf(info.get("startTime")));
        b.userId = u.id();
        b.userName = u.name();
        b.seats = String.join(",", seats);
        b.seatCount = seats.size();
        b.totalAmount = price.multiply(BigDecimal.valueOf(seats.size()));
        b.expiresAt = Instant.now().plusSeconds(holdMinutes * 60L);
        bookings.save(b);
        for (String s : seats) {
            BookedSeat bs = new BookedSeat();
            bs.showtimeId = showtimeId;
            bs.seatCode = s;
            bs.bookingId = b.id;
            seatsRepo.save(bs); // vi phạm UNIQUE sẽ ném DataIntegrityViolationException tại đây
        }
        log(b, null, "PENDING_PAYMENT", u.id());
        return b;
    }

    public List<String> takenSeats(Long showtimeId) {
        return seatsRepo.findByShowtimeId(showtimeId).stream().map(s -> s.seatCode).sorted(seatOrder()).toList();
    }

    // ------------------------------------------------------------------ thanh toán (giả lập)

    /**
     * Thanh toán giả lập. Gọi lại khi đơn đã thanh toán thì trả về đơn cũ (idempotent), không tạo giao dịch trùng.
     * success=false mô phỏng thanh toán thất bại: đơn vẫn giữ ghế đến khi hết hạn để thử lại.
     */
    @Transactional
    public PayResult pay(Auth.User u, Long id, String method, boolean success) {
        Booking b = ownedBy(u, find(id));
        if ("PAID".equals(b.status) || "USED".equals(b.status)) return new PayResult(b, false, false, false);
        if (!"PENDING_PAYMENT".equals(b.status)) {
            throw new ApiException(409, "INVALID_STATE", "Không thể thanh toán đơn đang ở trạng thái " + b.status);
        }
        if (b.expiresAt != null && b.expiresAt.isBefore(Instant.now())) {
            release(b, "EXPIRED", 0L);
            return new PayResult(b, false, true, false);
        }
        String m = method == null ? "CARD" : method.toUpperCase();
        if (!METHODS.contains(m)) {
            throw new ApiException(400, "VALIDATION_ERROR", "Phương thức thanh toán phải là CARD, MOMO, VNPAY hoặc BANKING");
        }
        Payment p = new Payment();
        p.bookingId = b.id;
        p.amount = b.totalAmount;
        p.method = m;
        p.transactionId = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (!success) {
            p.status = "FAILED";
            payments.save(p);
            return new PayResult(b, false, false, true);
        }
        p.status = "SUCCESS";
        payments.save(p);
        b.paidAt = Instant.now();
        b.ticketCode = newTicketCode();
        move(b, Set.of("PENDING_PAYMENT"), "PAID", u.id());
        return new PayResult(b, true, false, false);
    }

    // ------------------------------------------------------------------ hủy, hết hạn, soát vé

    @Transactional
    public CancelResult cancel(Auth.User u, Long id, String reason) {
        Booking b = find(id);
        if (!u.id().equals(b.userId) && !u.hasRole("ADMIN")) {
            throw new ApiException(403, "FORBIDDEN", "Chỉ người đặt vé mới được hủy");
        }
        if (!Set.of("PENDING_PAYMENT", "PAID").contains(b.status)) {
            throw new ApiException(409, "INVALID_STATE", "Không thể chuyển đơn từ " + b.status + " sang CANCELLED");
        }
        boolean wasPaid = "PAID".equals(b.status);
        if (wasPaid && !u.hasRole("ADMIN") && b.startTime != null && b.startTime.isBefore(LocalDateTime.now().plusHours(2))) {
            throw new ApiException(409, "TOO_LATE", "Chỉ được hủy vé đã thanh toán trước giờ chiếu ít nhất 2 giờ");
        }
        b.cancelReason = reason;
        release(b, "CANCELLED", u.id());
        if (wasPaid) { // hoàn tiền giả lập
            for (Payment p : payments.findByBookingIdOrderByCreatedAtAsc(b.id)) {
                if ("SUCCESS".equals(p.status)) {
                    p.status = "REFUNDED";
                    payments.save(p);
                }
            }
        }
        return new CancelResult(b, wasPaid);
    }

    /** Quét các đơn chờ thanh toán đã quá hạn giữ ghế rồi nhả ghế. Trả về danh sách đơn vừa hết hạn để báo cho người dùng. */
    @Transactional
    public List<Booking> expireOverdue() {
        List<Booking> overdue = bookings.findByStatusAndExpiresAtBefore("PENDING_PAYMENT", Instant.now());
        overdue.forEach(b -> release(b, "EXPIRED", 0L));
        return overdue;
    }

    /** Soát vé tại rạp: chỉ vé đã thanh toán mới vào được, và chỉ một lần. */
    @Transactional
    public Booking checkin(Auth.User u, String ticketCode) {
        Booking b = bookings.findByTicketCode(ticketCode.trim().toUpperCase())
                .orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy vé"));
        move(b, Set.of("PAID"), "USED", u.id());
        return b;
    }

    // ------------------------------------------------------------------ truy vấn

    public Booking find(Long id) {
        return bookings.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy đơn đặt vé"));
    }

    public Booking ownedBy(Auth.User u, Booking b) {
        if (!u.hasRole("ADMIN") && !u.id().equals(b.userId)) {
            throw new ApiException(403, "FORBIDDEN", "Đơn đặt vé này không phải của bạn");
        }
        return b;
    }

    public List<Booking> mine(Long userId) {
        return bookings.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<Booking> all() {
        return bookings.findAllByOrderByCreatedAtDesc();
    }

    public List<BookingHistory> historyOf(Long id) {
        return history.findByBookingIdOrderByChangedAtAsc(id);
    }

    public List<Payment> paymentsOf(Long id) {
        return payments.findByBookingIdOrderByCreatedAtAsc(id);
    }

    /** Thống kê cho trang quản trị: số đơn theo trạng thái, doanh thu, ghế đã bán, phim doanh thu cao nhất. */
    public Map<String, Object> stats() {
        List<Booking> list = bookings.findAll();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (String s : List.of("PENDING_PAYMENT", "PAID", "USED", "CANCELLED", "EXPIRED")) byStatus.put(s, 0L);
        BigDecimal revenue = BigDecimal.ZERO;
        long seatsSold = 0;
        Map<String, BigDecimal> byMovie = new LinkedHashMap<>();
        Map<String, Long> seatsByMovie = new LinkedHashMap<>();
        for (Booking b : list) {
            byStatus.merge(b.status, 1L, Long::sum);
            if ("PAID".equals(b.status) || "USED".equals(b.status)) {
                revenue = revenue.add(b.totalAmount == null ? BigDecimal.ZERO : b.totalAmount);
                seatsSold += b.seatCount;
                byMovie.merge(String.valueOf(b.movieTitle), b.totalAmount == null ? BigDecimal.ZERO : b.totalAmount, BigDecimal::add);
                seatsByMovie.merge(String.valueOf(b.movieTitle), (long) b.seatCount, Long::sum);
            }
        }
        List<Map<String, Object>> top = byMovie.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed()).limit(5)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("title", e.getKey());
                    m.put("revenue", e.getValue());
                    m.put("seats", seatsByMovie.get(e.getKey()));
                    return m;
                }).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalBookings", list.size());
        out.put("byStatus", byStatus);
        out.put("revenue", revenue);
        out.put("seatsSold", seatsSold);
        out.put("topMovies", top);
        return out;
    }

    // ------------------------------------------------------------------ hỗ trợ

    /** Nhả ghế (xóa khỏi booked_seats) rồi chuyển trạng thái. */
    private void release(Booking b, String to, Long by) {
        seatsRepo.deleteByBookingId(b.id);
        String from = b.status;
        b.status = to;
        bookings.save(b);
        log(b, from, to, by);
    }

    /** Máy trạng thái: chỉ chuyển từ các trạng thái hợp lệ, ngược lại trả 409 INVALID_STATE. */
    private void move(Booking b, Set<String> allowedFrom, String to, Long by) {
        if (!allowedFrom.contains(b.status)) {
            throw new ApiException(409, "INVALID_STATE", "Không thể chuyển đơn từ " + b.status + " sang " + to);
        }
        String from = b.status;
        b.status = to;
        bookings.save(b);
        log(b, from, to, by);
    }

    private void log(Booking b, String from, String to, Long by) {
        BookingHistory h = new BookingHistory();
        h.bookingId = b.id;
        h.fromStatus = from;
        h.toStatus = to;
        h.changedBy = by;
        history.save(h);
    }

    private List<String> normalize(List<String> input) {
        List<String> seats = new ArrayList<>(input.stream().filter(s -> s != null).map(s -> s.trim().toUpperCase()).distinct().toList());
        if (seats.isEmpty() || seats.size() > MAX_SEATS) {
            throw new ApiException(400, "VALIDATION_ERROR", "Chọn từ 1 đến " + MAX_SEATS + " ghế");
        }
        for (String s : seats) {
            if (!SEAT.matcher(s).matches()) throw new ApiException(400, "VALIDATION_ERROR", "Mã ghế không hợp lệ: " + s);
        }
        seats.sort(seatOrder());
        return seats;
    }

    private static Comparator<String> seatOrder() {
        return Comparator.comparing((String s) -> s.charAt(0)).thenComparingInt(s -> Integer.parseInt(s.substring(1)));
    }

    private String newTicketCode() {
        while (true) {
            StringBuilder sb = new StringBuilder("CG-");
            for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            String code = sb.toString();
            if (bookings.findByTicketCode(code).isEmpty()) return code;
        }
    }
}
