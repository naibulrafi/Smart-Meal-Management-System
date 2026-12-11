package com.smartmeal.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One money movement: a deposit, a bazar purchase or an other expense.
 *
 * <p>
 * All three OOP classes ({@code Deposit}, {@code BazarRecord},
 * {@code OtherExpense}) share this table. The {@link TransactionKind}
 * column tells them apart.
 * </p>
 */
@Entity
@Table(name = "money_transaction")
public class TransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TransactionKind kind;

    @Column(nullable = false)
    private LocalDate txDate;

    /**
     * Money is stored as DECIMAL(12,2) - the database counterpart of BigDecimal.
     */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    /** Deposits come from one member; expenses are mess-wide (null). */
    private Long memberId;

    /** Mess this transaction belongs to (owner's user id); scopes every query. */
    private Long messOwnerId;

    @Column(length = 40)
    private String category; // Bazar / Gas bill / ...

    @Column(length = 60)
    private String counterparty; // market name or "paid to"

    @Column(length = 100)
    private String paymentMethod;

    @Column(length = 255)
    private String note;

    public TransactionEntity() {
    }

    public TransactionEntity(TransactionKind kind, LocalDate txDate, BigDecimal amount) {
        this.kind = kind;
        this.txDate = txDate;
        this.amount = amount;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TransactionKind getKind() {
        return kind;
    }

    public void setKind(TransactionKind kind) {
        this.kind = kind;
    }

    public LocalDate getTxDate() {
        return txDate;
    }

    public void setTxDate(LocalDate txDate) {
        this.txDate = txDate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Long getMessOwnerId() {
        return messOwnerId;
    }

    public void setMessOwnerId(Long messOwnerId) {
        this.messOwnerId = messOwnerId;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getCounterparty() {
        return counterparty;
    }

    public void setCounterparty(String counterparty) {
        this.counterparty = counterparty;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
