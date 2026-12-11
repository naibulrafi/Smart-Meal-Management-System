package com.smartmeal.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link Money} - proves BigDecimal arithmetic, overloading and the
 * Java Object class contract (equals/hashCode).
 */
class MoneyTest {

    @Test
    @DisplayName("Money uses BigDecimal and never loses precision")
    void precisionIsExact() {
        Money sum = Money.of("0.10").plus(Money.of("0.20"));
        // with double this would be 0.30000000000000004
        assertEquals(new BigDecimal("0.30"), sum.getAmount());
    }

    @Test
    @DisplayName("plus() is overloaded: Money, BigDecimal and long")
    void plusOverloads() {
        Money base = Money.of(100);
        assertEquals(Money.of(150), base.plus(Money.of(50)));
        assertEquals(Money.of(125), base.plus(new BigDecimal("25")));
        assertEquals(Money.of(101), base.plus(1L));
    }

    @Test
    @DisplayName("equals ignores scale but hashCode agrees with equals")
    void equalsAndHashCode() {
        Money a = new Money(new BigDecimal("5.0"));
        Money b = new Money(new BigDecimal("5.00"));
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, Money.of(6));
        assertFalse(a.equals(null));
        assertFalse(a.equals("5.00"));
    }

    @Test
    @DisplayName("toString is formatted with two decimals")
    void toStringFormatting() {
        assertEquals("1234.50", Money.of("1234.5").toString());
    }

    @Test
    @DisplayName("zero / negative helpers")
    void signHelpers() {
        assertTrue(Money.zero().isZero());
        assertTrue(Money.of(-1).isNegative());
        assertTrue(Money.of(1).isPositive());
        assertEquals(Money.of(1), Money.of(-1).abs());
        assertTrue(Money.of(10).greaterThan(Money.of(9)));
    }

    @Test
    @DisplayName("null amount is normalised to zero (encapsulation keeps state valid)")
    void nullBecomesZero() {
        assertTrue(new Money(null).isZero());
    }
}
