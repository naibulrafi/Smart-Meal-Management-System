package com.smartmeal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A meal row sent to the UI. */
public record MealResponse(
                Long id,
                Long memberId,
                String memberName,
                String roomNo,
                LocalDate date,
                int breakfast,
                int lunch,
                int dinner,
                int total,
                String note) {
}
