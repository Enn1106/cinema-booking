package com.cinema.notification.common;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/** Danh tính do API Gateway gắn vào header sau khi kiểm tra JWT (dịch vụ không tự kiểm tra token). */
public final class Auth {
    private Auth() {}

    public record User(Long id, String role, String name) {
        public boolean hasRole(String... roles) {
            for (String r : roles) {
                if (r.equals(role)) return true;
            }
            return false;
        }
    }

    public static User current(HttpServletRequest req) {
        String id = req.getHeader("X-User-Id");
        if (id == null || id.isBlank()) return null;
        String name = req.getHeader("X-User-Name");
        if (name != null) name = URLDecoder.decode(name, StandardCharsets.UTF_8);
        try {
            return new User(Long.valueOf(id), req.getHeader("X-User-Role"), name);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static User require(HttpServletRequest req, String... roles) {
        User u = current(req);
        if (u == null) throw new ApiException(401, "UNAUTHORIZED", "Cần đăng nhập");
        if (roles.length > 0 && !u.hasRole(roles)) throw new ApiException(403, "FORBIDDEN", "Không đủ quyền thực hiện");
        return u;
    }
}
