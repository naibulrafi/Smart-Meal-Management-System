package com.smartmeal.service;

import java.time.YearMonth;

/** Parses the "2026-11" month strings used by the REST API. */
public final class MonthSupport {

    private MonthSupport() {
    }

    /**
     * @param text "yyyy-MM" or null/blank for the current month
     * @throws IllegalArgumentException when the text is not a valid month
     */
    public static YearMonth parse(String text) {
        if (text == null || text.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(text.trim());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Month must look like 2026-11 (got '" + text + "')");
        }
    }
}
