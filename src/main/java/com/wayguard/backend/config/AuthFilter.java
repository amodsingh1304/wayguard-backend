package com.wayguard.backend.config;

import com.wayguard.backend.model.User;
import com.wayguard.backend.service.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

@Component
@Order(1)
public class AuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthFilter.class);

    private final AuthService authService;

    public AuthFilter(AuthService authService) {
        this.authService = authService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (path.equals("/api/v1/places/mine") && "GET".equals(method)) {
            return false;
        }
        if (path.startsWith("/api/v1/places") && ("POST".equals(method) || "PUT".equals(method) || "DELETE".equals(method))) {
            return false;
        }
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("Auth failed {} {}: missing or malformed Authorization header", request.getMethod(), request.getRequestURI());
            writeError(response, "Missing or invalid Authorization header");
            return;
        }

        String token = authHeader.substring(7);
        Optional<User> user = authService.findByToken(token);

        if (user.isEmpty()) {
            log.warn("Auth failed {} {}: invalid or expired token", request.getMethod(), request.getRequestURI());
            writeError(response, "Invalid or expired token");
            return;
        }

        request.setAttribute("currentUser", user.get());
        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
