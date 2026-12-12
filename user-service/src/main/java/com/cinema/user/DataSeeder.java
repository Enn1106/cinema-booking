package com.cinema.user;

import com.cinema.user.model.UserAccount;
import com.cinema.user.model.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** Nạp 3 tài khoản thử (mật khẩu chung: Demo@123). Thứ tự tạo cố định: admin=1, user=2, user2=3. */
@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;

    @Value("${app.seed:true}")
    private boolean seed;

    public DataSeeder(UserRepository users) {
        this.users = users;
    }

    @Override
    public void run(String... args) {
        if (!seed || users.count() > 0) return;
        String hash = new BCryptPasswordEncoder().encode("Demo@123");
        users.save(make("admin@demo.vn", hash, "Quản trị viên", "0900 000 001", "ADMIN", "Quản lý rạp", true));
        users.save(make("user@demo.vn", hash, "Trần Minh Khang", "0911 222 333", "USER", null, false));
        users.save(make("user2@demo.vn", hash, "Lê Thu Hà", "0933 444 555", "USER", null, false));
    }

    private UserAccount make(String email, String hash, String name, String phone, String role, String title, boolean verified) {
        UserAccount u = new UserAccount();
        u.email = email;
        u.passwordHash = hash;
        u.fullName = name;
        u.phone = phone;
        u.role = role;
        u.title = title;
        u.verified = verified;
        return u;
    }
}
