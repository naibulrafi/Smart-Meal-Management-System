package com.smartmeal.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Abstract parent of every money movement (deposits and expenses).
 *
 * <p>
 * SYLLABUS ----- Abstraction: {@code Transaction} is abstract; you cannot
 * write {@code new Transaction(...)}. It stores what ALL transactions share
 * (date, amount, note, optional member) and forces subclasses to answer
 * {@link #getTransactionType()} and {@link #describe()}.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Association: a transaction is <em>associated</em> with the
 * {@link Member} who paid or benefited. The member reference is nullable
 * because a bazar expense is a mess-wide cost, not a single member's cost -
 * that is a 0..1 association (in UML: {@code Transaction "0..1" --> Member}).
 * </p>
 *
 * <p>
 * SYLLABUS ----- Runtime polymorphism: {@code List<Transaction>} can hold
 * {@link Deposit}, {@link BazarRecord} and {@link OtherExpense} objects; the
 * {@link #describe()} call below dispatches to the real subclass at runtime
 * (dynamic method dispatch).
 * </p>
 */
public abstract class Transaction implements Serializable, Comparable<Transaction> {

    private static final long serialVersionUID = 1L;

    private Long id;
    private LocalDate date;
    private Money amount;
    private String note;

    /** ASSOCIATION (0..1): null for mess-wide expenses. */
    private Member member;

    protected Transaction(LocalDate date, Money amount, String note, Member member) {
        if (date == null) {
            throw new IllegalArgumentException("Transaction date is required");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Transaction amount is required");
        }
        this.date = date;
        this.amount = amount;
        this.note = note;
        this.member = member;
    }

    // ------------------------------------------------------------------
    // Abstract methods: what each subclass must define
    // ------------------------------------------------------------------
    /** DEPOSIT / BAZAR / OTHER_EXPENSE. */
    public abstract TransactionType getTransactionType();

    /** One human-readable line, e.g. "Deposit of 3000.00 by Rafi on 2026-12-01". */
    public abstract String describe();

    /**
     * True when the money flows INTO the mess (a deposit). Expenses return
     * false. Used by the balance calculation.
     */
    public abstract boolean isCredit();

    // ------------------------------------------------------------------
    // Shared behaviour
    // ------------------------------------------------------------------
    /** Signed amount: +amount for credits, -amount for expenses. */
    public Money signedAmount() {
        return isCredit() ? amount : amount.negate();
    }

    public boolean belongsTo(Long memberId) {
        return member != null && Objects.equals(member.getId(), memberId);
    }

    public boolean isInMonth(int year, int month) {
        return date.getYear() == year && date.getMonthValue() == month;
    }

    /** Sorting: newest first, then by id (stable ordering for the UI). */
    @Override
    public int compareTo(Transaction other) {
        int byDate = other.date.compareTo(this.date);
        if (byDate != 0) {
            return byDate;
        }
        return Long.compare(other.id == null ? 0 : other.id, this.id == null ? 0 : this.id);
    }

    // ------------------------------------------------------------------
    // Encapsulation
    // ------------------------------------------------------------------
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public Money getAmount() {
        return amount;
    }

    public void setAmount(Money amount) {
        this.amount = amount;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Member getMember() {
        return member;
    }

    public void setMember(Member member) {
        this.member = member;
    }

    public BigDecimal getAmountValue() {
        return amount.getAmount();
    }

    @Override
    public String toString() {
        return getTransactionType() + "[" + date + ", " + amount + ", "
                + (member == null ? "mess-wide" : member.getUsername()) + "]";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        Transaction other = (Transaction) obj;
        return Objects.equals(id, other.id)
                && Objects.equals(date, other.date)
                && amount.equals(other.amount);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getClass(), id, date, amount);
    }
}
