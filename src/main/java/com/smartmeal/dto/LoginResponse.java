package com.smartmeal.dto;

/**
 * Login response: who logged in and what that user may do.
 * {@code permissions} is the role's {@code describePermissions()} text, so the
 * web UI can show it directly. {@code messOwnerId} is the mess every query of
 * this session must be scoped to; {@code superAdmin} marks the platform owner
 * who approves new meal-manager registrations.
 */
public record LoginResponse(
                Long userId,
                String username,
                String fullName,
                String role,
                String roleTag,
                String dashboardTitle,
                String permissions,
                boolean adminLevel,
                Long messOwnerId,
                boolean superAdmin,
                String messName) {
}
