package com.smartmeal.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One bazar trip: a purchase of groceries for the mess.
 *
 * <p>
 * SYLLABUS ----- Composition: a bazar record <em>owns</em> its list of
 * purchased items. We create the list inside the constructor, return a
 * read-only view from {@link #getItems()}, and never let outside code replace
 * it. Delete the bazar record and its items disappear - the items cannot exist
 * without their purchase.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Method overloading: {@link #addItem(String, Money)} and
 * {@link #addItem(String, Money, int)} - same name, different parameters.
 * </p>
 */
public class BazarRecord extends Expense {

    private static final long serialVersionUID = 1L;

    /** COMPOSITION: created and owned by this object. */
    private final List<BazarItem> items = new ArrayList<>();

    /** Where the shopping happened (e.g. "New Market"). */
    private String market;

    public BazarRecord(LocalDate date, Money amount, String note, String market) {
        super(date, amount, note, "Bazar"); // Expense(...) -> Transaction(...)
        this.market = market;
    }

    public BazarRecord(Long id, LocalDate date, Money amount, String note, String market) {
        this(date, amount, note, market);
        setId(id);
    }

    @Override
    public TransactionType getTransactionType() {
        return TransactionType.BAZAR;
    }

    @Override
    public String describe() {
        return "Bazar of " + getAmount() + " at " + (market == null ? "market" : market)
                + " on " + getDate() + " (" + items.size() + " item lines)";
    }

    // ---------------- Compile-time polymorphism (overloading) ----------------
    /** Add an item with a single quantity. */
    public void addItem(String name, Money unitPrice) {
        addItem(name, unitPrice, 1);
    }

    /** Add an item with a quantity. */
    public void addItem(String name, Money unitPrice, int quantity) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item name is required");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Item quantity must be positive");
        }
        items.add(new BazarItem(name, unitPrice, quantity));
    }

    /** Read-only view: callers cannot bypass {@link #addItem}. */
    public List<BazarItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public String getMarket() {
        return market;
    }

    public void setMarket(String market) {
        this.market = market;
    }

    /**
     * An immutable line item of a bazar purchase.
     *
     * <p>
     * Encapsulation: all fields final, no setters. An item, once bought,
     * cannot be edited - a new record should be created instead.
     * </p>
     */
    public static final class BazarItem implements java.io.Serializable {

        private static final long serialVersionUID = 1L;

        private final String name;
        private final Money unitPrice;
        private final int quantity;

        public BazarItem(String name, Money unitPrice, int quantity) {
            this.name = name;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
        }

        public String getName() {
            return name;
        }

        public Money getUnitPrice() {
            return unitPrice;
        }

        public int getQuantity() {
            return quantity;
        }

        public Money getLineTotal() {
            return unitPrice.multiply(quantity);
        }

        @Override
        public String toString() {
            return name + " x" + quantity + " @ " + unitPrice + " = " + getLineTotal();
        }
    }
}
