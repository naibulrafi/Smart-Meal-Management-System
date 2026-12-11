package com.smartmeal.model;

import java.time.LocalDate;

/**
 * Abstract parent of all expenses (bazar + other).
 *
 * <p>
 * SYLLABUS ----- Hierarchical inheritance: {@link BazarRecord} and
 * {@link OtherExpense} both extend {@code Expense}, which extends
 * {@code Transaction}. The shared "expense" logic lives here once, so each
 * subclass only adds what is different.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Design trade-off: should {@code Expense} exist at all?
 * Yes - the monthly report needs "total expense = bazar + other" and both
 * expense types share the {@link #getCategory()} concept. Without this layer
 * every caller would have to write {@code if (t instanceof BazarRecord || t
 * instanceof OtherExpense)} - a code smell. The abstract class replaces those
 * conditionals with polymorphism.
 * </p>
 */
public abstract class Expense extends Transaction {

    private static final long serialVersionUID = 1L;

    /** Free-text category: "Rice", "Vegetables", "Gas bill", ... */
    private String category;

    protected Expense(LocalDate date, Money amount, String note, String category) {
        // mess-wide expenses: no member (association 0..1)
        super(date, amount, note, null);
        this.category = (category == null || category.isBlank()) ? "General" : category;
    }

    @Override
    public final boolean isCredit() {
        // every expense takes money OUT of the mess account.
        // "final" prevents a subclass from accidentally breaking this rule.
        return false;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }
}
