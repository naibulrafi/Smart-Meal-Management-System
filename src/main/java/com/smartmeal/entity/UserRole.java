package com.smartmeal.entity;

/**
 * Database-side role labels. Stored as a string column, and mapped to the
 * matching domain class in {@link com.smartmeal.service.DomainMapper}.
 */
public enum UserRole {
    ADMIN,
    MANAGER,
    MEMBER,
    STAFF
}
