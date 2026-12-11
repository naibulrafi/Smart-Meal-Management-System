package com.smartmeal.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A pending "Register as Meal Manager" application.
 *
 * <p>
 * The applicant has NO account yet: this row only becomes a real
 * {@link UserEntity} (role MANAGER, owner of a brand-new empty mess) when
 * the super admin approves it. Rejecting simply deletes the row.
 * </p>
 */
@Entity
@Table(name = "manager_registration_request",
        uniqueConstraints = @UniqueConstraint(name = "uk_reg_username", columnNames = "username"))
public class ManagerRegistrationRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 60)
    private String username;

    /** BCrypt hash of the password chosen at registration time. */
    @Column(nullable = false, length = 80)
    private String passwordHash;

    @Column(length = 20)
    private String phone;

    @Column(length = 120)
    private String messName;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getMessName() {
        return messName;
    }

    public void setMessName(String messName) {
        this.messName = messName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
