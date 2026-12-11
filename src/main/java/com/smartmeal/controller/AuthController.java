package com.smartmeal.controller;

import com.smartmeal.dto.LoginRequest;
import com.smartmeal.dto.LoginResponse;
import com.smartmeal.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * Authentication endpoints.
 *
 * <p>
 * {@code POST /api/auth/login} is the first call the web interface makes.
 * The reply tells the UI which dashboard to open (ADMIN vs MEMBER).
 * </p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.username(), request.password());
    }

    /** Simple health check used by the web interface's status bar. */
    @GetMapping("/ping")
    public String ping() {
        return "Smart Meal API is running";
    }
}
