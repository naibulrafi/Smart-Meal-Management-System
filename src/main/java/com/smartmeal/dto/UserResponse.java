package com.smartmeal.dto;

/**
 * A user/member as seen by the UI. Money fields are {@code BigDecimal} so the
 * client receives exact decimal values (never floating point).
 */
public record UserResponse(
                Long id,
                String username,
                String fullName,
                String phone,
                String role,
                String roomNo,
                String messName,
                String jobTitle,
                boolean active,
                java.math.BigDecimal totalDeposit,
                int totalMeals,
                java.math.BigDecimal mealCost,
                java.math.BigDecimal due) {
}
