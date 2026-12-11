package com.smartmeal.model;

import com.smartmeal.util.MoneyUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Immutable value object representing an amount of money.
 *
 * <p>
 * SYLLABUS ----- Encapsulation: the only field {@code amount} is
 * {@code private final}; nobody can change it from outside, every read goes
 * through {@link #getAmount()}.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Java Object Class: this class overrides
 * {@code toString()}, {@code equals()} and {@code hashCode()} so that two
 * {@code Money} objects with the same value are considered equal (this is
 * called <em>value semantics</em>).
 * </p>
 *
 * <p>
 * SYLLABUS ----- Object Serialization: implements {@link Serializable} so it
 * can be written with an {@code ObjectOutputStream}.
 * </p>
 *
 * <p>
 * Why {@code BigDecimal} and not {@code double}? {@code double} cannot
 * represent 0.1 exactly, so repeated additions of money create rounding
 * errors. {@code BigDecimal} is exact and is the Java standard for finance.
 * </p>
 */
public final class Money implements Comparable<Money>, Serializable {

    private static final long serialVersionUID = 1L;

    private final BigDecimal amount;

    public Money(BigDecimal amount) {
        // a Money object can never hold "null" - we normalise it to zero
        this.amount = (amount == null) ? BigDecimal.ZERO : amount;
    }

    public static Money zero() {
        return new Money(BigDecimal.ZERO);
    }

    public static Money of(String text) {
        return MoneyUtils.toMoney(text);
    }

    public static Money of(long value) {
        return MoneyUtils.toMoney(value);
    }

    public BigDecimal getAmount() {
        return amount;
    }

    // ---------------- Compile-time polymorphism (overloading) ----------------
    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money plus(BigDecimal other) {
        return new Money(amount.add(other));
    }

    public Money plus(long other) {
        return new Money(amount.add(BigDecimal.valueOf(other)));
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(other.amount));
    }

    public Money multiply(BigDecimal factor) {
        return new Money(amount.multiply(factor));
    }

    public Money multiply(long factor) {
        return new Money(amount.multiply(BigDecimal.valueOf(factor)));
    }

    public Money negate() {
        return new Money(amount.negate());
    }

    public Money abs() {
        return new Money(amount.abs());
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    /** True when this amount is larger than {@code other}. */
    public boolean greaterThan(Money other) {
        return amount.compareTo(other.amount) > 0;
    }

    // ---------------- Java Object Class methods ----------------
    @Override
    public String toString() {
        return MoneyUtils.format(amount);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true; // same reference
        }
        if (!(obj instanceof Money)) {
            return false; // wrong type
        }
        Money other = (Money) obj;
        // compareTo == 0 treats 5.0 and 5.00 as equal (scale is ignored)
        return amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount.stripTrailingZeros());
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }
}
