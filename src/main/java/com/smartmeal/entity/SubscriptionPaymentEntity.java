package com.smartmeal.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One subscription payment record for a meal manager: the first month on
 * approval, then every renewal when the super admin extends. Manager name
 * and username are copied here so history survives even if the manager is
 * later removed. Amount may be null when no amount was recorded.
 */
@Entity
@Table(name = "subscription_payment")
public class SubscriptionPaymentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long managerId;

    @Column(length = 100)
    private String managerName;

    @Column(length = 60)
    private String username;

    /** FIRST_SUBSCRIPTION or RENEWAL. */
    @Column(length = 30)
    private String kind;

    private int months;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    private LocalDate subscriptionEndsAt;

    @Column(nullable = false)
    private LocalDateTime recordedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getManagerId() { return managerId; }
    public void setManagerId(Long managerId) { this.managerId = managerId; }
    public String getManagerName() { return managerName; }
    public void setManagerName(String managerName) { this.managerName = managerName; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public int getMonths() { return months; }
    public void setMonths(int months) { this.months = months; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDate getSubscriptionEndsAt() { return subscriptionEndsAt; }
    public void setSubscriptionEndsAt(LocalDate subscriptionEndsAt) { this.subscriptionEndsAt = subscriptionEndsAt; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}
