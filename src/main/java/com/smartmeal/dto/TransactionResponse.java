package com.smartmeal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One line of the transaction history. */
public record TransactionResponse(
                Long id,
                LocalDate date,
                String type,
                String description,
                BigDecimal amount,
                Long memberId,
                String memberName,
                boolean credit) {
}
