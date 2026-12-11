package com.smartmeal.model;

import java.time.LocalDate;

/**
 * Any expense that is not a bazar purchase: gas bill, cook salary, utensils,
 * rent, etc.
 *
 * <p>
 * SYLLABUS ----- Inheritance: {@code OtherExpense extends Expense extends
 * Transaction} - a three-level chain.
 * </p>
 */
public class OtherExpense extends Expense {

    private static final long serialVersionUID = 1L;

    /** Who received the money: "Gas company", "Cook", ... */
    private String paidTo;

    public OtherExpense(LocalDate date, Money amount, String note, String category, String paidTo) {
        super(date, amount, note, category);
        this.paidTo = paidTo;
    }

    public OtherExpense(Long id, LocalDate date, Money amount, String note, String category, String paidTo) {
        this(date, amount, note, category, paidTo);
        setId(id);
    }

    @Override
    public TransactionType getTransactionType() {
        return TransactionType.OTHER_EXPENSE;
    }

    @Override
    public String describe() {
        return "Expense of " + getAmount() + " for " + getCategory()
                + (paidTo == null ? "" : " paid to " + paidTo) + " on " + getDate();
    }

    public String getPaidTo() {
        return paidTo;
    }

    public void setPaidTo(String paidTo) {
        this.paidTo = paidTo;
    }
}
