package com.smartmeal.config;

import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.SecureRandom;
import java.util.Base64;

/** Adds a per-session synchronizer token to every server-rendered page in production. */
@ControllerAdvice
@Profile("prod")
public class CsrfTokenAdvice {
    public static final String SESSION_KEY = "SMART_MEAL_CSRF";
    private static final SecureRandom RANDOM = new SecureRandom();

    @ModelAttribute
    public void exposeToken(HttpSession session, Model model) {
        String token = (String) session.getAttribute(SESSION_KEY);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(SESSION_KEY, token);
        }
        model.addAttribute("csrfToken", token);
    }
}
