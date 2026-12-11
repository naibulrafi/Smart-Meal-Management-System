package com.smartmeal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Meal entry. One day, three individual meals - because the mess needs a
 * separate breakfast/lunch/dinner management screen.
 */
public record MealRequest(
                @NotNull(message = "Member id is required") Long memberId,
                @NotNull(message = "Date is required") LocalDate date,
                @Min(0) @Max(5) int breakfast,
                @Min(0) @Max(5) int lunch,
                @Min(0) @Max(5) int dinner,
                String note) {
}
