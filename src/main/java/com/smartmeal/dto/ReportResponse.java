package com.smartmeal.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * The computed monthly report sent to the UI.
 * All money values are BigDecimal and all maths happened on the server.
 */
public record ReportResponse(
                int year,
                int month,
                String title,
                int totalMeals,
                BigDecimal totalDeposit,
                BigDecimal totalBazar,
                BigDecimal totalOtherExpense,
                BigDecimal totalExpense,
                BigDecimal mealRate,
                BigDecimal messBalance,
                List<MemberBalanceRow> members,
                LocalDateTime generatedAt) {

        /** One row of the report's member table. */
        public record MemberBalanceRow(
                        Long memberId,
                        String username,
                        String fullName,
                        int meals,
                        BigDecimal deposit,
                        BigDecimal mealCost,
                        BigDecimal due) {
        }
}
