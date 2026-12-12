package com.cinema.user.api;

import com.cinema.user.common.ApiException;
import com.cinema.user.model.UserAccount;
import com.cinema.user.model.UserRepository;
import com.cinema.user.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final JwtService jwt;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(UserRepository users, JwtService jwt) {
        this.users = users;
        this.jwt = jwt;
    }

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, message = "Mật khẩu tối thiểu 6 ký tự") String password,
            @NotBlank String fullName,
            String phone) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> register(@Valid @RequestBody RegisterRequest r) {
        if (users.existsByEmailIgnoreCase(r.email())) {
            throw new ApiException(409, "EMAIL_EXISTS", "Email đã được đăng ký");
        }
        UserAccount u = new UserAccount();
        u.email = r.email().trim().toLowerCase();
        u.passwordHash = encoder.encode(r.password());
        u.fullName = r.fullName().trim();
        u.phone = r.phone();
        // Đăng ký công khai luôn là USER; ADMIN do quản trị viên cấp.
        u.role = "USER";
        users.save(u);
        return response(u);
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest r) {
        UserAccount u = users.findByEmailIgnoreCase(r.email().trim())
                .orElseThrow(() -> new ApiException(401, "UNAUTHORIZED", "Email hoặc mật khẩu không đúng"));
        if (!encoder.matches(r.password(), u.passwordHash)) {
            throw new ApiException(401, "UNAUTHORIZED", "Email hoặc mật khẩu không đúng");
        }
        return response(u);
    }

    private Map<String, Object> response(UserAccount u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("token", jwt.issue(u));
        m.put("user", u);
        return m;
    }
}
