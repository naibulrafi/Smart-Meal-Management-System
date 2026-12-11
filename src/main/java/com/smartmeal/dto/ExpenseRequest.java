package com.smartmeal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Body for one expense: bazar purchases AND other expenses share this record
 * because the fields are the same; {@code kind} chooses between them
 * ("BAZAR" or "OTHER").
 */
public record ExpenseRequest(
                @NotBlank(message = "Kind must be BAZAR or OTHER") String kind,
                @NotNull(message = "Date is required") LocalDate date,
                @NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Expense must be greater than 0") BigDecimal amount,
                String category,
                String marketOrVendor,
                String note) {
}
