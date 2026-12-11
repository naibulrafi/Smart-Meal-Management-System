package com.smartmeal.model;

import java.time.LocalDate;

/**
 * Money a member handed over to the mess (a "joma" in Bangladeshi mess
 * terminology).
 *
 * <p>
 * SYLLABUS ----- Inheritance: {@code Deposit extends Transaction}.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Constructor chaining + {@code super} keyword: both
 * constructors call {@code super(...)} as their first statement.
 * </p>
 */
public class Deposit extends Transaction {

    private static final long serialVersionUID = 1L;

    /** How the money arrived: CASH, BKASH, NAGAD, BANK. */
    private String paymentMethod;

    public Deposit(LocalDate date, Money amount, String note, Member member, String paymentMethod) {
        super(date, amount, note, member); // super -> Transaction(...)
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "CASH" : paymentMethod;
    }

    public Deposit(Long id, LocalDate date, Money amount, String note, Member member, String paymentMethod) {
        this(date, amount, note, member, paymentMethod);
        setId(id);
    }

    @Override
    public TransactionType getTransactionType() {
        return TransactionType.DEPOSIT;
    }

    @Override
    public boolean isCredit() {
        return true; // money comes in
    }

    @Override
    public String describe() {
        String who = getMember() == null ? "unknown member" : getMember().getFullName();
        return "Deposit of " + getAmount() + " from " + who
                + " on " + getDate() + " via " + paymentMethod;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }
}
