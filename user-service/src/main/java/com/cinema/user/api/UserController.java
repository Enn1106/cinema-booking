package com.cinema.user.api;

import com.cinema.user.common.ApiException;
import com.cinema.user.common.Auth;
import com.cinema.user.model.UserAccount;
import com.cinema.user.model.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository users;

    public UserController(UserRepository users) {
        this.users = users;
    }

    public record ProfileRequest(String fullName, String phone, String title, String avatarUrl) {}

    public record RoleRequest(String role) {}

    @GetMapping("/me")
    public UserAccount me(HttpServletRequest req) {
        Auth.User cur = Auth.require(req);
        return users.findById(cur.id()).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy tài khoản"));
    }

    @PutMapping("/me")
    public UserAccount update(HttpServletRequest req, @RequestBody ProfileRequest r) {
        Auth.User cur = Auth.require(req);
        UserAccount u = users.findById(cur.id()).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy tài khoản"));
        if (r.fullName() != null && !r.fullName().isBlank()) u.fullName = r.fullName().trim();
        if (r.phone() != null) u.phone = r.phone();
        if (r.title() != null) u.title = r.title();
        if (r.avatarUrl() != null) u.avatarUrl = r.avatarUrl();
        return users.save(u);
    }

    /** Thông tin công khai của người đăng tin (không có email). */
    @GetMapping("/{id}")
    public Map<String, Object> publicProfile(@PathVariable Long id) {
        UserAccount u = users.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy người dùng"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id);
        m.put("fullName", u.fullName);
        m.put("title", u.title);
        m.put("phone", u.phone);
        m.put("avatarUrl", u.avatarUrl);
        m.put("verified", u.verified);
        m.put("role", u.role);
        return m;
    }

    @PatchMapping("/{id}/role")
    public UserAccount changeRole(HttpServletRequest req, @PathVariable Long id, @RequestBody RoleRequest r) {
        Auth.require(req, "ADMIN");
        if (r.role() == null || !Set.of("USER", "ADMIN").contains(r.role())) {
            throw new ApiException(400, "VALIDATION_ERROR", "Vai trò phải là USER hoặc ADMIN");
        }
        UserAccount u = users.findById(id).orElseThrow(() -> new ApiException(404, "NOT_FOUND", "Không tìm thấy người dùng"));
        u.role = r.role();
        return users.save(u);
    }
}
