package com.smartmeal.controller;

import jakarta.servlet.http.HttpSession;

/**
 * Small, presentation-only helper around the {@link HttpSession}.
 *
 * <p>
 * The web layer stores the login payload (produced by {@code AuthService}) in
 * the session after a successful sign-in. This class reads it back so every
 * Thymeleaf controller does not repeat the same {@code session.getAttribute}
 * calls. <b>It contains no business logic</b> - all rules stay in the service
 * layer, exactly as for the REST API.
 * </p>
 */
final class SessionUser {

    static final String USER_ID = "userId";
    static final String USERNAME = "username";
    static final String FULL_NAME = "fullName";
    static final String ROLE = "role";
    static final String ROLE_TAG = "roleTag";
    static final String ADMIN_LEVEL = "adminLevel";
    static final String DASHBOARD_TITLE = "dashboardTitle";
    static final String MESS_OWNER_ID = "messOwnerId";
    static final String SUPER_ADMIN = "superAdmin";
    static final String MESS_NAME = "messName";

    private SessionUser() {
    }

    /** True when someone is signed in. */
    static boolean isLoggedIn(HttpSession session) {
        return session.getAttribute(USER_ID) instanceof Long;
    }

    /** Admins and managers (they share meal/money management rights). */
    static boolean isAdmin(HttpSession session) {
        return isLoggedIn(session) && Boolean.TRUE.equals(session.getAttribute(ADMIN_LEVEL));
    }

    /** Members only: they see their personal dashboard and balance. */
    static boolean isMember(HttpSession session) {
        return isLoggedIn(session) && !isAdmin(session);
    }

    static Long id(HttpSession session) {
        Object value = session.getAttribute(USER_ID);
        return value instanceof Long id ? id : null;
    }

    /** The mess every query of this session is scoped to (owner's user id). */
    static Long messOwnerId(HttpSession session) {
        Object value = session.getAttribute(MESS_OWNER_ID);
        return value instanceof Long id ? id : null;
    }

    /** Platform owner: approves/rejects meal-manager registrations. */
    static boolean isSuperAdmin(HttpSession session) {
        return isLoggedIn(session) && Boolean.TRUE.equals(session.getAttribute(SUPER_ADMIN));
    }

    /**
     * Mess scope for REST calls: the signed-in user's mess. The legacy REST
     * API is blocked in production; in dev it still requires a login so one
     * mess can never read or change another mess's data through it.
     */
    static Long requireMessOwnerId(HttpSession session) {
        Long messId = messOwnerId(session);
        if (messId == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "Sign in required");
        }
        return messId;
    }

    static String messName(HttpSession session) {
        Object value = session.getAttribute(MESS_NAME);
        return value == null ? null : value.toString();
    }

    static String fullName(HttpSession session) {
        Object value = session.getAttribute(FULL_NAME);
        return value == null ? "" : value.toString();
    }

    static String roleTag(HttpSession session) {
        Object value = session.getAttribute(ROLE_TAG);
        return value == null ? "" : value.toString();
    }
}
