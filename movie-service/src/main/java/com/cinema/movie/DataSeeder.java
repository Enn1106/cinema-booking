package com.cinema.movie;

import com.cinema.movie.model.Cinema;
import com.cinema.movie.model.CinemaRepository;
import com.cinema.movie.model.Movie;
import com.cinema.movie.model.MovieRepository;
import com.cinema.movie.model.Showtime;
import com.cinema.movie.model.ShowtimeRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Dữ liệu mẫu (giả lập): 8 phim, 3 rạp, suất chiếu 5 ngày tới. Nạp lại suất chiếu khi đã hết suất tương lai. */
@Component
public class DataSeeder implements CommandLineRunner {
    private static final LocalTime[] SLOTS = {LocalTime.of(10, 0), LocalTime.of(14, 30), LocalTime.of(19, 30), LocalTime.of(21, 45)};

    private final MovieRepository movies;
    private final CinemaRepository cinemas;
    private final ShowtimeRepository showtimes;

    @Value("${app.seed:true}")
    private boolean seed;

    public DataSeeder(MovieRepository movies, CinemaRepository cinemas, ShowtimeRepository showtimes) {
        this.movies = movies;
        this.cinemas = cinemas;
        this.showtimes = showtimes;
    }

    @Override
    public void run(String... args) {
        if (!seed) return;
        if (movies.count() == 0) {
            movie("Đêm Hà Nội", "Tâm lý", 118, 8.1, "T16", "NOW_SHOWING", "Một đêm dài ở thủ đô, nơi những số phận lạ lùng giao nhau.");
            movie("Mùa hè cuối", "Tình cảm", 105, 7.6, "T13", "NOW_SHOWING", "Mùa hè cuối cấp của nhóm bạn thân và những điều chưa kịp nói.");
            movie("Biển lặng", "Hành động", 132, 7.9, "T16", "NOW_SHOWING", "Cuộc rượt đuổi trên biển để cứu con tàu khỏi vụ cướp.");
            movie("Con đường mưa", "Chính kịch", 110, 7.4, "T13", "NOW_SHOWING", "Người đưa thư già và chuyến đi cuối cùng qua miền núi.");
            movie("Thành phố không ngủ", "Hình sự", 124, 8.3, "T18", "NOW_SHOWING", "Điều tra viên truy tìm kẻ đứng sau chuỗi vụ án đêm.");
            movie("Cậu bé và bầu trời", "Hoạt hình", 96, 8.0, "P", "NOW_SHOWING", "Cậu bé tìm đường đưa chú chim nhỏ về với bầu trời.");
            movie("Ký ức mùa thu", "Tâm lý", 112, 0.0, "T13", "COMING_SOON", "Sắp công chiếu.");
            movie("Hành trình về phương Bắc", "Phiêu lưu", 128, 0.0, "T13", "COMING_SOON", "Sắp công chiếu.");
        }
        if (cinemas.count() == 0) {
            cinema("CinemaGo Quận 1", "123 Nguyễn Huệ, Quận 1", "TP. Hồ Chí Minh");
            cinema("CinemaGo Cầu Giấy", "45 Trần Thái Tông, Cầu Giấy", "Hà Nội");
            cinema("CinemaGo Thủ Đức", "88 Võ Văn Ngân, TP. Thủ Đức", "TP. Hồ Chí Minh");
        }
        if (showtimes.countByStartTimeAfter(LocalDateTime.now()) == 0) {
            List<Movie> now = movies.findAll().stream().filter(m -> "NOW_SHOWING".equals(m.status)).toList();
            List<Cinema> cs = cinemas.findAll();
            List<Showtime> out = new ArrayList<>();
            LocalDate today = LocalDate.now();
            for (int d = 0; d < 5; d++) {
                for (int i = 0; i < now.size(); i++) {
                    for (int k = 0; k < 2; k++) {
                        LocalTime t = SLOTS[(i + k * 2) % 4];
                        LocalDateTime start = LocalDateTime.of(today.plusDays(d), t);
                        if (!start.isAfter(LocalDateTime.now())) continue;
                        Showtime s = new Showtime();
                        s.movieId = now.get(i).id;
                        s.cinemaId = cs.get((i + d) % cs.size()).id;
                        s.room = "Phòng " + (i % 3 + 1);
                        s.startTime = start;
                        s.price = new BigDecimal(t.getHour() >= 19 ? 95000 : 80000);
                        s.seatRows = 6 + (i % 3);
                        s.seatCols = 10;
                        out.add(s);
                    }
                }
            }
            showtimes.saveAll(out);
        }
    }

    private void movie(String title, String genre, int minutes, double rating, String age, String status, String desc) {
        Movie m = new Movie();
        m.title = title;
        m.genre = genre;
        m.durationMinutes = minutes;
        m.rating = rating;
        m.ageRating = age;
        m.status = status;
        m.description = desc;
        movies.save(m);
    }

    private void cinema(String name, String address, String city) {
        Cinema c = new Cinema();
        c.name = name;
        c.address = address;
        c.city = city;
        cinemas.save(c);
    }
}
