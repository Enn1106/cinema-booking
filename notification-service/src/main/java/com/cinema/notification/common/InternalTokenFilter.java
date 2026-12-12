package com.cinema.notification.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Endpoint /internal/** chỉ cho dịch vụ khác gọi, phải có header X-Internal-Token. */
@Component
public class InternalTokenFilter extends OncePerRequestFilter {
    @Value("${app.internal-token}")
    private String token;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (req.getRequestURI().startsWith("/internal") && !token.equals(req.getHeader("X-Internal-Token"))) {
            res.setStatus(403);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"status\":403,\"code\":\"FORBIDDEN\",\"message\":\"Chỉ dịch vụ nội bộ được gọi\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
