package com.smartmeal.model;

/** The kind of money movement recorded in the mess book. */
public enum TransactionType {
    DEPOSIT("Deposit"),
    BAZAR("Bazar expense"),
    OTHER_EXPENSE("Other expense");

    private final String label;

    TransactionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
