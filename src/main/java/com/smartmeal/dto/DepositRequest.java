package com.smartmeal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Body for recording a deposit.
 *
 * <p>
 * {@code @DecimalMin} is the validation counterpart of our
 * {@code InvalidAmountException} - it stops bad amounts before the service
 * layer even sees them.
 * </p>
 */
public record DepositRequest(
                @NotNull(message = "Member id is required") Long memberId,
                @NotNull(message = "Date is required") LocalDate date,
                @NotNull(message = "Amount is required") @DecimalMin(value = "1.00", message = "Deposit must be at least 1.00") BigDecimal amount,
                String paymentMethod,
                String note) {
}
