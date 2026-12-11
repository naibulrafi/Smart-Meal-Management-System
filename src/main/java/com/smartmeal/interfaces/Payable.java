package com.smartmeal.interfaces;

import com.smartmeal.model.Money;

/**
 * Anything that owes or is owed money can implement {@link Payable}.
 *
 * <p>
 * SYLLABUS ----- Interfaces (Final). All four members below are
 * <em>abstract methods</em>: an interface declares a contract and leaves the
 * implementation to the classes that "implement" it. This is the purest form
 * of abstraction in Java - the method bodies are completely unspecified.
 * </p>
 *
 * <p>
 * Design note: we did not use an abstract class here because a "payable"
 * thing has no shared state. An interface lets completely unrelated classes
 * (a {@code Member}, a {@code BazarRecord}, ...) share one contract.
 * </p>
 */
public interface Payable {

    /** Amount that is still owed (positive) or still refundable (negative). */
    Money getDueAmount();

    /** Record a payment towards this payable object. */
    void pay(Money amount);

    /** True when nothing is owed and nothing has to be refunded. */
    default boolean isSettled() {
        return getDueAmount().isZero();
    }

    /** Human readable payment summary shown in the UI. */
    String getPaymentSummary();
}
