package com.smartmeal.entity;

/**
 * Kinds of money movements stored in the {@link TransactionEntity} table.
 *
 * <p>
 * Unlike the OOP model (which uses a class hierarchy), a relational table
 * stores all rows in ONE table with a discriminator column - the standard
 * "single table inheritance" mapping. Both views exist because they answer
 * different questions: the model is good for Java logic, the table is good for
 * SQL queries.
 * </p>
 */
public enum TransactionKind {
    DEPOSIT,
    BAZAR,
    OTHER_EXPENSE
}
