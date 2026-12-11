package com.smartmeal.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Everything the member dashboard needs, in one request. */
public record DashboardResponse(
                Long memberId,
                String fullName,
                String roomNo,
                int year,
                int month,
                BigDecimal mealRate,
                int totalMeals,
                BigDecimal totalDeposit,
                BigDecimal mealCost,
                BigDecimal due,
                BigDecimal messTotalMeals,
                BigDecimal messTotalExpense,
                List<MealResponse> recentMeals,
                List<TransactionResponse> recentTransactions,
                LocalDateTime generatedAt) {
}
