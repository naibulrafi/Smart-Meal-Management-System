package com.smartmeal.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Production-only CSRF protection, login throttling and baseline response headers. */
@Component
@Profile("prod")
public class ProductionProtectionFilter extends OncePerRequestFilter {
    private final ProductionLoginRateLimiter rateLimiter;

    public ProductionProtectionFilter(ProductionLoginRateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");

        boolean loginPost = "POST".equalsIgnoreCase(request.getMethod()) && "/login".equals(request.getRequestURI());
        String username = loginPost ? request.getParameter("username") : null;
        String address = clientAddress(request);

        if (loginPost && rateLimiter.isBlocked(username, address)) {
            response.sendError(429, "Too many login attempts. Please wait 15 minutes and try again.");
            return;
        }

        if (isUnsafeMethod(request.getMethod())) {
            HttpSession session = request.getSession(false);
            String expected = session == null ? null : (String) session.getAttribute(CsrfTokenAdvice.SESSION_KEY);
            String supplied = request.getParameter("_csrf");
            if (!constantTimeEquals(expected, supplied)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token.");
                return;
            }
        }

        chain.doFilter(request, response);

        if (loginPost) {
            String location = response.getHeader("Location");
            if (response.getStatus() < 400 && location != null && location.contains("/dashboard")) {
                rateLimiter.succeeded(username, address);
            } else {
                rateLimiter.failed(username, address);
            }
        }
    }

    private static boolean isUnsafeMethod(String method) {
        return "POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method) || "DELETE".equalsIgnoreCase(method);
    }

    private static boolean constantTimeEquals(String expected, String supplied) {
        if (expected == null || supplied == null) return false;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                supplied.getBytes(StandardCharsets.UTF_8));
    }

    private static String clientAddress(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",", 2)[0].trim();
        return request.getRemoteAddr();
    }
}
